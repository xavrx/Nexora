import Fastify from "fastify";
import cors from "@fastify/cors";
import rateLimit from "@fastify/rate-limit";
import websocket from "@fastify/websocket";
import argon2 from "argon2";
import pg from "pg";
import { validateNexPackage } from "./nex-package.js";
import { randomBytes, createHash } from "node:crypto";
import { S3Client, PutObjectCommand, GetObjectCommand, HeadObjectCommand } from "@aws-sdk/client-s3";
import { getSignedUrl } from "@aws-sdk/s3-request-presigner";

const { Pool } = pg;
for (const key of ["DATABASE_URL","S3_BUCKET","S3_ACCESS_KEY","S3_SECRET_KEY"]) {
  if (!process.env[key]) throw new Error("Missing environment variable: " + key);
}
const pool = new Pool({ connectionString: process.env.DATABASE_URL, max: 15 });
const bucket = process.env.S3_BUCKET;
const maxBytes = Number(process.env.MAX_PACKAGE_BYTES || 67108864);
const sessionDays = Math.max(1, Math.min(90, Number(process.env.SESSION_TTL_DAYS || 30)));
const s3 = new S3Client({
  region: process.env.S3_REGION || "us-east-1",
  endpoint: process.env.S3_ENDPOINT || undefined,
  forcePathStyle: process.env.S3_FORCE_PATH_STYLE === "true",
  credentials: { accessKeyId: process.env.S3_ACCESS_KEY, secretAccessKey: process.env.S3_SECRET_KEY }
});
const app = Fastify({ logger: true, bodyLimit: 1024 * 1024 });
app.decorateRequest("account", null);
await app.register(cors, { origin: (process.env.CORS_ORIGINS || "").split(",").filter(Boolean), credentials: true });
await app.register(rateLimit, { max: 120, timeWindow: "1 minute" });
await app.register(websocket, { options: { maxPayload: 16384 } });
const roomSockets = new Map();
const digest = value => createHash("sha256").update(value).digest();
const tokenOf = req => (req.headers.authorization || "").startsWith("Bearer ") ? req.headers.authorization.slice(7).trim() : "";
const error = (status, code, message) => { const e = new Error(message); e.statusCode = status; e.code = code; throw e; };
const auth = async req => {
  const token = tokenOf(req);
  if (!token) error(401, "AUTH_REQUIRED", "Sign in to continue.");
  const r = await pool.query("SELECT u.id,u.username,u.email,u.role FROM auth_sessions s JOIN users u ON u.id=s.user_id WHERE s.token_hash=$1 AND s.revoked_at IS NULL AND s.expires_at>now() AND u.status='active'", [digest(token)]);
  if (!r.rowCount) error(401, "INVALID_SESSION", "Session is invalid or expired.");
  req.account = r.rows[0];
};
const role = (...roles) => async req => { await auth(req); if (!roles.includes(req.account.role)) error(403,"FORBIDDEN","Your account cannot perform this action."); };
const slug = s => s.toLowerCase().replace(/[^a-z0-9]+/g,"-").replace(/^-|-$/g,"").slice(0,50) || "game";
app.setErrorHandler((e,req,reply) => {
  req.log.error(e);
  const status = Number(e.statusCode) || 500;
  reply.code(status).send({ error: { code: e.code || "INTERNAL_ERROR", message: status === 500 ? "The server could not complete the request." : e.message, request_id: req.id } });
});

app.get("/health", async () => { await pool.query("SELECT 1"); return { status:"ok", service:"nexora-api", api_version:"v1" }; });

app.post("/api/v1/auth/register", { config:{ rateLimit:{max:8,timeWindow:"1 hour"} } }, async (req,reply) => {
  const b=req.body||{};
  if (typeof b.username!=="string" || !/^[A-Za-z0-9_]{3,24}$/.test(b.username)) error(400,"INVALID_USERNAME","Username must be 3–24 letters, numbers or underscores.");
  // Reserve xavrx and common lookalike spellings for the project owner.
  // Normalize case and separators, and collapse repeated letters before comparison.
  const normalizedUsername = b.username.toLowerCase().replace(/[^a-z0-9]/g,"").replace(/(.)\1+/g,"$1");
  if (/xavrx/.test(normalizedUsername)) error(409,"USERNAME_RESERVED","This username is reserved and cannot be registered.");
  if (typeof b.email!=="string" || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(b.email) || b.email.length>254) error(400,"INVALID_EMAIL","Enter a valid email.");
  if (typeof b.password!=="string" || b.password.length<12 || b.password.length>128) error(400,"WEAK_PASSWORD","Password must contain 12–128 characters.");
  const client=await pool.connect();
  try {
    await client.query("BEGIN");
    const u=(await client.query("INSERT INTO users(username,email,password_hash) VALUES($1,lower($2),$3) RETURNING id,username,email,role,created_at",[b.username,b.email,await argon2.hash(b.password,{type:argon2.argon2id})])).rows[0];
    await client.query("INSERT INTO nx_wallets(user_id,balance_nx) VALUES($1,0)",[u.id]);
    const token=randomBytes(32).toString("base64url"), expires=new Date(Date.now()+sessionDays*86400000);
    await client.query("INSERT INTO auth_sessions(user_id,token_hash,expires_at) VALUES($1,$2,$3)",[u.id,digest(token),expires]);
    await client.query("COMMIT"); reply.code(201);
    return { user:{id:u.id,username:u.username,email:u.email,role:u.role},access_token:token,token_type:"Bearer",expires_at:expires.toISOString() };
  } catch(e) { await client.query("ROLLBACK"); if(e.code==="23505") error(409,"ACCOUNT_EXISTS","Username or email already exists."); throw e; } finally { client.release(); }
});
app.post("/api/v1/auth/login", { config:{rateLimit:{max:10,timeWindow:"15 minutes"}} }, async req => {
  const b=req.body||{};
  if(typeof b.login!=="string" || typeof b.password!=="string") error(400,"INVALID_CREDENTIALS","Enter username/email and password.");
  const r=await pool.query("SELECT * FROM users WHERE lower(username)=lower($1) OR lower(email)=lower($1) LIMIT 1",[b.login]);
  const u=r.rows[0];
  if(!u || u.status!=="active" || !(await argon2.verify(u.password_hash,b.password))) error(401,"LOGIN_FAILED","Username/email or password is incorrect.");
  const token=randomBytes(32).toString("base64url"), expires=new Date(Date.now()+sessionDays*86400000);
  await pool.query("INSERT INTO auth_sessions(user_id,token_hash,expires_at) VALUES($1,$2,$3)",[u.id,digest(token),expires]);
  return {user:{id:u.id,username:u.username,email:u.email,role:u.role},access_token:token,token_type:"Bearer",expires_at:expires.toISOString()};
});
app.post("/api/v1/auth/logout",{preHandler:auth},async req=>{
  await pool.query("UPDATE auth_sessions SET revoked_at=now() WHERE token_hash=$1 AND revoked_at IS NULL",[digest(tokenOf(req))]); return {ok:true};
});
app.get("/api/v1/me",{preHandler:auth},async req=>{
  const r=await pool.query("SELECT u.id,u.username,u.email,u.role,u.created_at,w.is_infinite,CASE WHEN w.is_infinite THEN NULL ELSE w.balance_nx END AS balance_nx FROM users u JOIN nx_wallets w ON w.user_id=u.id WHERE u.id=$1",[req.account.id]); return {user:r.rows[0]};
});

app.get("/api/v1/profiles/:username",async req=>{
  const r=await pool.query(
    "SELECT u.id,u.username,u.created_at,(SELECT COUNT(*)::int FROM published_games g WHERE g.creator_id=u.id AND g.visibility='public') AS published_games FROM users u WHERE lower(u.username)=lower($1) AND u.status='active'",
    [req.params.username]
  );
  if(!r.rowCount)error(404,"PROFILE_NOT_FOUND","Player profile not found.");
  return {profile:r.rows[0]};
});
app.get("/api/v1/creator/dashboard",{preHandler:auth},async req=>{
  const r=await pool.query(
    "SELECT (SELECT COUNT(*)::int FROM creator_drafts WHERE creator_id=$1) AS drafts,(SELECT COUNT(*)::int FROM submissions WHERE creator_id=$1) AS submissions,(SELECT COUNT(*)::int FROM submissions WHERE creator_id=$1 AND state IN ('uploaded','automated_checks','content_review','needs_human_review','appealed')) AS pending_review,(SELECT COUNT(*)::int FROM published_games WHERE creator_id=$1 AND visibility='public') AS published_games,(SELECT COUNT(*)::int FROM marketplace_assets WHERE creator_id=$1) AS marketplace_assets,(SELECT balance_nx FROM nx_wallets WHERE user_id=$1) AS balance_nx",
    [req.account.id]
  );
  return {dashboard:r.rows[0]};
});
app.post("/api/v1/creator/drafts",{preHandler:auth},async req=>{
  const b=req.body||{};
  if(typeof b.title!=="string" || b.title.trim().length<1 || b.title.length>80) error(400,"INVALID_TITLE","Title must be 1–80 characters.");
  const r=await pool.query("INSERT INTO creator_drafts(creator_id,title,description,genre,target_platform,metadata) VALUES($1,$2,$3,$4,'3ds',$5::jsonb) RETURNING *",[req.account.id,b.title.trim(),String(b.description||"").slice(0,4000),String(b.genre||"Other").slice(0,40),JSON.stringify(b.metadata||{})]); return {draft:r.rows[0]};
});
app.get("/api/v1/creator/drafts",{preHandler:auth},async req=>{
  const r=await pool.query("SELECT * FROM creator_drafts WHERE creator_id=$1 ORDER BY updated_at DESC LIMIT 100",[req.account.id]); return {items:r.rows};
});
app.patch("/api/v1/creator/drafts/:id",{preHandler:auth},async req=>{
  const b=req.body||{};
  const r=await pool.query("UPDATE creator_drafts SET title=COALESCE($1,title),description=COALESCE($2,description),genre=COALESCE($3,genre),metadata=COALESCE($4::jsonb,metadata),updated_at=now() WHERE id=$5 AND creator_id=$6 RETURNING *",[b.title??null,b.description??null,b.genre??null,b.metadata===undefined?null:JSON.stringify(b.metadata),req.params.id,req.account.id]);
  if(!r.rowCount) error(404,"DRAFT_NOT_FOUND","Draft not found."); return {draft:r.rows[0]};
});
app.post("/api/v1/creator/drafts/:id/upload-intents",{preHandler:auth},async req=>{
  const b=req.body||{};
  if(typeof b.filename!=="string" || !Number.isSafeInteger(b.bytes) || b.bytes<1 || b.bytes>maxBytes) error(413,"INVALID_UPLOAD","Filename or package size is invalid.");
  const d=await pool.query("SELECT id FROM creator_drafts WHERE id=$1 AND creator_id=$2",[req.params.id,req.account.id]); if(!d.rowCount) error(404,"DRAFT_NOT_FOUND","Draft not found.");
  const id=randomBytes(16).toString("hex"), ext=b.filename.toLowerCase().match(/\.(cia|3dsx|zip|nex|png|jpg|ogg|wav|json)$/)?.[0]||".bin";
  const key="users/"+req.account.id+"/uploads/"+id+ext, expires=new Date(Date.now()+900000), type=String(b.content_type||"application/octet-stream");
  await pool.query("INSERT INTO creator_upload_intents(id,draft_id,creator_id,object_key,original_filename,content_type,expected_bytes,expires_at) VALUES($1,$2,$3,$4,$5,$6,$7,$8)",[id,req.params.id,req.account.id,key,b.filename,type,b.bytes,expires]);
  const url=await getSignedUrl(s3,new PutObjectCommand({Bucket:bucket,Key:key,ContentType:type,ContentLength:b.bytes}),{expiresIn:900});
  return {upload_intent_id:id,method:"PUT",upload_url:url,expires_at:expires.toISOString(),required_headers:{"Content-Type":type}};
});
app.post("/api/v1/creator/drafts/:id/submit",{preHandler:auth},async req=>{
  const id=req.body?.upload_intent_id; if(typeof id!=="string") error(400,"UPLOAD_INTENT_REQUIRED","Upload intent is required.");
  const q=await pool.query("SELECT * FROM creator_upload_intents WHERE id=$1 AND draft_id=$2 AND creator_id=$3 AND consumed_at IS NULL AND expires_at>now()",[id,req.params.id,req.account.id]);
  const intent=q.rows[0]; if(!intent) error(404,"UPLOAD_NOT_FOUND","Upload intent is invalid, expired or already used.");
  const head=await s3.send(new HeadObjectCommand({Bucket:bucket,Key:intent.object_key}));
  if(Number(head.ContentLength)!==Number(intent.expected_bytes)) error(400,"UPLOAD_SIZE_MISMATCH","Uploaded package size does not match.");
  const obj=await s3.send(new GetObjectCommand({Bucket:bucket,Key:intent.object_key}));
  const data=Buffer.from(await obj.Body.transformToByteArray());
  if (intent.original_filename.toLowerCase().endsWith(".nex")) {
    const validation = validateNexPackage(data);
    if (!validation.ok) error(400,"INVALID_NEX_PACKAGE","NEX package failed structural validation: " + validation.reason);
  }
  const sha=createHash("sha256").update(data).digest("hex");
  const c=await pool.connect();
  try {
    await c.query("BEGIN");
    const d=await c.query("SELECT id FROM creator_drafts WHERE id=$1 AND creator_id=$2 FOR UPDATE",[req.params.id,req.account.id]); if(!d.rowCount) error(404,"DRAFT_NOT_FOUND","Draft not found.");
    const v=(await c.query("SELECT COALESCE(MAX(version),0)+1 AS n FROM submissions WHERE draft_id=$1",[req.params.id])).rows[0].n;
    const s=await c.query("INSERT INTO submissions(draft_id,creator_id,version,package_sha256,package_bytes,package_object_key,state) VALUES($1,$2,$3,$4,$5,$6,'uploaded') RETURNING *",[req.params.id,req.account.id,v,sha,data.length,intent.object_key]);
    const consumed=await c.query("UPDATE creator_upload_intents SET consumed_at=now() WHERE id=$1 AND consumed_at IS NULL AND expires_at>now() RETURNING id",[id]);
    if(!consumed.rowCount) error(409,"UPLOAD_ALREADY_CONSUMED","This upload has already been submitted.");
    await c.query("COMMIT"); return {submission:s.rows[0],package_sha256:sha};
  } catch(e) { await c.query("ROLLBACK"); throw e; } finally { c.release(); }
});
app.get("/api/v1/creator/submissions",{preHandler:auth},async req=>{
  const r=await pool.query("SELECT * FROM submissions WHERE creator_id=$1 ORDER BY created_at DESC LIMIT 100",[req.account.id]); return {items:r.rows};
});
app.post("/api/v1/creator/submissions/:id/appeals",{preHandler:auth},async req=>{
  const note=req.body?.explanation; if(typeof note!=="string" || note.trim().length<10 || note.length>2000) error(400,"APPEAL_REQUIRED","Appeal must contain 10–2000 characters.");
  const c=await pool.connect();
  try { await c.query("BEGIN"); const s=await c.query("SELECT id,state FROM submissions WHERE id=$1 AND creator_id=$2 FOR UPDATE",[req.params.id,req.account.id]);
    if(!s.rowCount || s.rows[0].state!=="rejected") error(409,"APPEAL_NOT_ALLOWED","Only rejected submissions can be appealed.");
    await c.query("UPDATE submissions SET state='appealed' WHERE id=$1",[req.params.id]);
    await c.query("INSERT INTO moderation_reviews(submission_id,decision,rule_ids,evidence,scanner_version,explanation) VALUES($1,'needs_human_review','[]'::jsonb,jsonb_build_array(jsonb_build_object('type','creator_appeal')),'appeal-v1',$2)",[req.params.id,note.trim()]);
    await c.query("COMMIT"); return {submission_id:req.params.id,state:"appealed"};
  } catch(e) { await c.query("ROLLBACK"); throw e; } finally { c.release(); }
});
app.get("/api/v1/moderation/queue",{preHandler:role("moderator","administrator")},async()=>{
  const r=await pool.query("SELECT s.id,s.version,s.package_sha256,d.title,d.genre,u.username AS creator FROM submissions s JOIN creator_drafts d ON d.id=s.draft_id JOIN users u ON u.id=s.creator_id WHERE s.state IN ('uploaded','automated_checks','content_review','needs_human_review','appealed') ORDER BY s.created_at LIMIT 100"); return {items:r.rows};
});
app.post("/api/v1/moderation/submissions/:id/decision",{preHandler:role("moderator","administrator")},async req=>{
  const b=req.body||{}; if(!["approve","reject","needs_human_review"].includes(b.decision) || typeof b.explanation!=="string" || b.explanation.length<5) error(400,"INVALID_REVIEW","A valid decision and explanation are required.");
  const state=b.decision==="approve"?"approved":b.decision==="reject"?"rejected":"needs_human_review";
  const c=await pool.connect();
  try { await c.query("BEGIN"); const s=await c.query("SELECT id FROM submissions WHERE id=$1 FOR UPDATE",[req.params.id]); if(!s.rowCount) error(404,"SUBMISSION_NOT_FOUND","Submission not found.");
    await c.query("INSERT INTO moderation_reviews(submission_id,reviewer_id,decision,rule_ids,evidence,scanner_version,explanation) VALUES($1,$2,$3,$4::jsonb,$5::jsonb,'human-v1',$6)",[req.params.id,req.account.id,b.decision,JSON.stringify(b.rule_ids||[]),JSON.stringify(b.evidence||[]),b.explanation]);
    await c.query("UPDATE submissions SET state=$1 WHERE id=$2",[state,req.params.id]); await c.query("COMMIT"); return {submission_id:req.params.id,state};
  } catch(e) { await c.query("ROLLBACK"); throw e; } finally { c.release(); }
});
app.post("/api/v1/creator/submissions/:id/publish",{preHandler:auth},async req=>{
  const c=await pool.connect();
  try { await c.query("BEGIN"); const s=await c.query("SELECT s.*,d.title FROM submissions s JOIN creator_drafts d ON d.id=s.draft_id WHERE s.id=$1 AND s.creator_id=$2 FOR UPDATE",[req.params.id,req.account.id]);
    if(!s.rowCount || s.rows[0].state!=="approved") error(409,"NOT_APPROVED","Only approved submissions can be published.");
    const row=s.rows[0], g=await c.query("INSERT INTO published_games(submission_id,creator_id,slug,title,price_nx) VALUES($1,$2,$3,$4,0) RETURNING *",[row.id,req.account.id,slug(row.title)+"-"+row.id.slice(0,8),row.title]);
    await c.query("INSERT INTO game_versions(game_id,submission_id,version_label) VALUES($1,$2,'1.0.0')",[g.rows[0].id,row.id]);
    await c.query("UPDATE submissions SET state='published' WHERE id=$1",[row.id]); await c.query("COMMIT"); return {game:g.rows[0],version:"1.0.0"};
  } catch(e) { await c.query("ROLLBACK"); throw e; } finally { c.release(); }
});

app.post("/api/v1/creator/games/:id/versions",{preHandler:auth},async req=>{
  const b=req.body||{};
  if(typeof b.submission_id!=="string" || typeof b.version_label!=="string" || !/^[0-9]+\.[0-9]+\.[0-9]+$/.test(b.version_label))error(400,"INVALID_VERSION","Submission ID and semantic version (x.y.z) are required.");
  const c=await pool.connect();
  try{
    await c.query("BEGIN");
    const game=await c.query("SELECT id FROM published_games WHERE id=$1 AND creator_id=$2 FOR UPDATE",[req.params.id,req.account.id]);
    if(!game.rowCount)error(404,"GAME_NOT_FOUND","Your published game was not found.");
    const sub=await c.query("SELECT id,state FROM submissions WHERE id=$1 AND creator_id=$2 FOR UPDATE",[b.submission_id,req.account.id]);
    if(!sub.rowCount || sub.rows[0].state!=="approved")error(409,"VERSION_NOT_APPROVED","Only your approved submissions can become game updates.");
    await c.query("INSERT INTO game_versions(game_id,submission_id,version_label,release_notes) VALUES($1,$2,$3,$4)",[req.params.id,b.submission_id,b.version_label,String(b.release_notes||"").slice(0,2000)]);
    await c.query("UPDATE published_games SET submission_id=$1 WHERE id=$2",[b.submission_id,req.params.id]);
    await c.query("UPDATE submissions SET state='published' WHERE id=$1",[b.submission_id]);
    await c.query("COMMIT");return {game_id:req.params.id,version:b.version_label,state:"published"};
  }catch(e){await c.query("ROLLBACK");if(e.code==="23505")error(409,"VERSION_EXISTS","This version label or submission has already been used.");throw e;}finally{c.release();}
});
app.get("/api/v1/catalog/games",async req=>{
  const q=String(req.query?.q||"").slice(0,80), limit=Math.max(1,Math.min(50,Number(req.query?.limit)||20));
  const r=await pool.query("SELECT g.id,g.slug,g.title,g.price_nx,g.published_at,u.username AS creator,d.description,d.genre,gv.version_label FROM published_games g JOIN users u ON u.id=g.creator_id JOIN submissions s ON s.id=g.submission_id JOIN creator_drafts d ON d.id=s.draft_id LEFT JOIN game_versions gv ON gv.submission_id=s.id WHERE g.visibility='public' AND ($1='' OR g.title ILIKE '%'||$1||'%' OR d.genre ILIKE '%'||$1||'%') ORDER BY g.published_at DESC LIMIT $2",[q,limit]); return {items:r.rows};
});
app.get("/api/v1/catalog/games/:id/versions",async req=>{
  const g=await pool.query("SELECT id FROM published_games WHERE (id::text=$1 OR slug=$1) AND visibility='public'",[req.params.id]);
  if(!g.rowCount)error(404,"GAME_NOT_FOUND","Game not found.");
  const r=await pool.query("SELECT version_label,release_notes,created_at FROM game_versions WHERE game_id=$1 ORDER BY created_at DESC",[g.rows[0].id]);
  return {items:r.rows};
});
app.get("/api/v1/catalog/games/:id/download",{preHandler:auth},async req=>{
  const r=await pool.query("SELECT g.id,g.creator_id,g.price_nx,s.package_object_key FROM published_games g JOIN submissions s ON s.id=g.submission_id WHERE (g.id::text=$1 OR g.slug=$1) AND g.visibility='public'",[req.params.id]);
  if(!r.rowCount) error(404,"GAME_NOT_FOUND","Game not found.");
  const game=r.rows[0];
  if(Number(game.price_nx)>0 && game.creator_id!==req.account.id) {
    const owned=await pool.query("SELECT id FROM game_purchases WHERE buyer_id=$1 AND game_id=$2",[req.account.id,game.id]);
    if(!owned.rowCount) error(403,"PURCHASE_REQUIRED","Purchase this game before downloading it.");
  }
  const url=await getSignedUrl(s3,new GetObjectCommand({Bucket:bucket,Key:game.package_object_key}),{expiresIn:300});
  return {download_url:url,expires_in_seconds:300};
});
app.get("/api/v1/catalog/games/:id",async req=>{
  const r=await pool.query("SELECT g.id,g.slug,g.title,g.price_nx,u.username AS creator,d.description,d.genre,s.package_bytes,gv.version_label FROM published_games g JOIN users u ON u.id=g.creator_id JOIN submissions s ON s.id=g.submission_id JOIN creator_drafts d ON d.id=s.draft_id LEFT JOIN game_versions gv ON gv.submission_id=s.id WHERE (g.id::text=$1 OR g.slug=$1) AND g.visibility='public'",[req.params.id]);
  if(!r.rowCount) error(404,"GAME_NOT_FOUND","Game not found."); return {game:r.rows[0]};
});
app.post("/api/v1/catalog/games/:id/reports",{preHandler:auth},async req=>{
  const reason=req.body?.reason; if(typeof reason!=="string" || reason.trim().length<3 || reason.length>1000) error(400,"INVALID_REPORT","Report reason must contain 3–1000 characters.");
  const r=await pool.query("INSERT INTO game_reports(game_id,reporter_id,reason) SELECT id,$2,$3 FROM published_games WHERE id=$1 AND visibility='public' ON CONFLICT DO NOTHING RETURNING id,status",[req.params.id,req.account.id,reason.trim()]);
  if(!r.rowCount) error(404,"GAME_NOT_FOUND","Game not found or report already submitted."); return {report:r.rows[0]};
});
app.patch("/api/v1/creator/games/:id/price",{preHandler:auth},async req=>{
  const price=req.body?.price_nx;
  if(!Number.isSafeInteger(price) || price<0 || price>1000000) error(400,"INVALID_PRICE","Price must be between 0 and 1,000,000 NX.");
  const r=await pool.query("UPDATE published_games SET price_nx=$1 WHERE id=$2 AND creator_id=$3 RETURNING id,title,price_nx",[price,req.params.id,req.account.id]);
  if(!r.rowCount) error(404,"GAME_NOT_FOUND","Your published game was not found."); return {game:r.rows[0]};
});
app.post("/api/v1/creator/assets",{preHandler:auth},async req=>{
  const b=req.body||{};
  if(typeof b.submission_id!=="string" || typeof b.title!=="string" || b.title.trim().length<1 || b.title.length>80 || !Number.isSafeInteger(b.price_nx) || b.price_nx<1 || b.price_nx>1000000) error(400,"INVALID_ASSET","An approved submission, title and valid NX price are required.");
  const s=await pool.query("SELECT package_object_key,package_sha256 FROM submissions WHERE id=$1 AND creator_id=$2 AND state IN ('approved','published')",[b.submission_id,req.account.id]);
  if(!s.rowCount) error(403,"ASSET_SOURCE_NOT_APPROVED","Assets must come from your approved submission.");
  const r=await pool.query("INSERT INTO marketplace_assets(creator_id,title,description,object_key,package_sha256,price_nx,status) VALUES($1,$2,$3,$4,$5,$6,'pending') RETURNING id,title,price_nx,status",[req.account.id,b.title.trim(),String(b.description||"").slice(0,2000),s.rows[0].package_object_key,s.rows[0].package_sha256,b.price_nx]);
  return {asset:r.rows[0]};
});
app.get("/api/v1/marketplace/assets",async req=>{
  const q=String(req.query?.q||"").slice(0,80),limit=Math.max(1,Math.min(50,Number(req.query?.limit)||20));
  const r=await pool.query("SELECT a.id,a.title,a.description,a.price_nx,u.username AS creator FROM marketplace_assets a JOIN users u ON u.id=a.creator_id WHERE a.status='approved' AND ($1='' OR a.title ILIKE '%'||$1||'%') ORDER BY a.created_at DESC LIMIT $2",[q,limit]);return {items:r.rows};
});
app.get("/api/v1/moderation/reports",{preHandler:role("moderator","administrator")},async()=>{
  const r=await pool.query("SELECT r.id,r.reason,r.status,r.created_at,g.id AS game_id,g.title,u.username AS reporter FROM game_reports r JOIN published_games g ON g.id=r.game_id JOIN users u ON u.id=r.reporter_id WHERE r.status IN ('open','reviewing') ORDER BY r.created_at LIMIT 100");
  return {items:r.rows};
});
app.post("/api/v1/moderation/reports/:id/decision",{preHandler:role("moderator","administrator")},async req=>{
  const decision=req.body?.decision;
  if(!["dismiss","resolve","remove_game"].includes(decision) || typeof req.body?.explanation!=="string" || req.body.explanation.trim().length<5 || req.body.explanation.length>2000)error(400,"INVALID_REPORT_DECISION","Decision and a 5–2,000 character explanation are required.");
  const c=await pool.connect();
  try{
    await c.query("BEGIN");
    const report=await c.query("SELECT id,game_id FROM game_reports WHERE id=$1 FOR UPDATE",[req.params.id]);
    if(!report.rowCount)error(404,"REPORT_NOT_FOUND","Report not found.");
    if(decision==="remove_game")await c.query("UPDATE published_games SET visibility='suspended' WHERE id=$1",[report.rows[0].game_id]);
    const status=decision==="dismiss"?"dismissed":"resolved";
    await c.query("UPDATE game_reports SET status=$1 WHERE id=$2",[status,req.params.id]);
    await c.query("INSERT INTO game_report_reviews(report_id,reviewer_id,decision,explanation) VALUES($1,$2,$3,$4)",[req.params.id,req.account.id,decision,String(req.body?.explanation||"").slice(0,2000)]);
    await c.query("COMMIT");return {report_id:req.params.id,status,game_suspended:decision==="remove_game"};
  }catch(e){await c.query("ROLLBACK");throw e;}finally{c.release();}
});
app.post("/api/v1/moderation/assets/:id/decision",{preHandler:role("moderator","administrator")},async req=>{
  const decision=req.body?.decision;if(!["approve","reject"].includes(decision))error(400,"INVALID_DECISION","Decision must be approve or reject.");
  const r=await pool.query("UPDATE marketplace_assets SET status=$1 WHERE id=$2 AND status='pending' RETURNING id,status",[decision==="approve"?"approved":"rejected",req.params.id]);
  if(!r.rowCount)error(404,"ASSET_NOT_FOUND","Pending asset not found.");return {asset:r.rows[0]};
});
app.post("/api/v1/catalog/games/:id/purchase",{preHandler:auth},async req=>{
  const key=req.headers["idempotency-key"];
  if(typeof key!=="string" || key.length<8 || key.length>128)error(400,"IDEMPOTENCY_KEY_REQUIRED","Send a unique Idempotency-Key header.");
  const c=await pool.connect();
  try{
    await c.query("BEGIN");
    const game=await c.query("SELECT id,creator_id,price_nx,title FROM published_games WHERE id=$1 AND visibility='public' FOR UPDATE",[req.params.id]);
    if(!game.rowCount)error(404,"GAME_NOT_FOUND","Game not found.");
    const g=game.rows[0];if(g.creator_id===req.account.id)error(400,"OWN_GAME","You already own this game.");
    if(Number(g.price_nx)<1)error(400,"FREE_GAME","This game is free; no purchase is needed.");
    const owned=await c.query("SELECT id FROM game_purchases WHERE buyer_id=$1 AND game_id=$2",[req.account.id,g.id]);
    if(owned.rowCount){await c.query("COMMIT");return {owned:true,already_purchased:true};}
    const ids=[req.account.id,g.creator_id].sort();
    const wallets=await c.query("SELECT user_id,balance_nx,is_infinite FROM nx_wallets WHERE user_id=ANY($1::uuid[]) ORDER BY user_id FOR UPDATE",[ids]);
    if(wallets.rowCount!==2)error(409,"WALLET_UNAVAILABLE","Wallet unavailable.");
    const buyer=wallets.rows.find(x=>x.user_id===req.account.id);
    if(!buyer.is_infinite && Number(buyer.balance_nx)<Number(g.price_nx))error(409,"INSUFFICIENT_NX","Not enough NX.");
    const tx=await c.query("INSERT INTO nx_transactions(idempotency_key,actor_id,reason,related_object_id) VALUES($1,$2,'game_purchase',$3) RETURNING id",[key,req.account.id,g.id]);
    await c.query("INSERT INTO nx_ledger_entries(transaction_id,user_id,delta_nx) VALUES($1,$2,$3),($1,$4,$5)",[tx.rows[0].id,req.account.id,-Number(g.price_nx),g.creator_id,Number(g.price_nx)]);
    await c.query("INSERT INTO game_purchases(buyer_id,game_id,transaction_id) VALUES($1,$2,$3)",[req.account.id,g.id,tx.rows[0].id]);
    await c.query("COMMIT");return {owned:true,game_id:g.id,paid_nx:Number(g.price_nx)};
  }catch(e){await c.query("ROLLBACK");if(e.code==="23505")error(409,"PURCHASE_REPLAY","This idempotency key has already been used.");throw e;}finally{c.release();}
});
app.get("/api/v1/marketplace/assets/:id/download",{preHandler:auth},async req=>{
  const a=await pool.query("SELECT id,creator_id,object_key FROM marketplace_assets WHERE id=$1 AND status='approved'",[req.params.id]);
  if(!a.rowCount)error(404,"ASSET_NOT_FOUND","Approved asset not found.");
  if(a.rows[0].creator_id!==req.account.id){
    const owned=await pool.query("SELECT id FROM marketplace_purchases WHERE buyer_id=$1 AND asset_id=$2",[req.account.id,req.params.id]);
    if(!owned.rowCount)error(403,"PURCHASE_REQUIRED","Purchase this asset before downloading it.");
  }
  const url=await getSignedUrl(s3,new GetObjectCommand({Bucket:bucket,Key:a.rows[0].object_key}),{expiresIn:300});
  return {download_url:url,expires_in_seconds:300};
});
app.post("/api/v1/marketplace/assets/:id/purchase",{preHandler:auth},async req=>{
  const key=req.headers["idempotency-key"];
  if(typeof key!=="string" || key.length<8 || key.length>128)error(400,"IDEMPOTENCY_KEY_REQUIRED","Send a unique Idempotency-Key header.");
  const c=await pool.connect();
  try{
    await c.query("BEGIN");
    const asset=await c.query("SELECT id,creator_id,price_nx,title FROM marketplace_assets WHERE id=$1 AND status='approved' FOR UPDATE",[req.params.id]);
    if(!asset.rowCount)error(404,"ASSET_NOT_FOUND","Approved asset not found.");
    const a=asset.rows[0];if(a.creator_id===req.account.id)error(400,"OWN_ASSET","You cannot purchase your own asset.");
    const owned=await c.query("SELECT id FROM marketplace_purchases WHERE buyer_id=$1 AND asset_id=$2",[req.account.id,a.id]);
    if(owned.rowCount){await c.query("COMMIT");return {owned:true,already_purchased:true};}
    const ids=[req.account.id,a.creator_id].sort();
    const wallets=await c.query("SELECT user_id,balance_nx,is_infinite FROM nx_wallets WHERE user_id=ANY($1::uuid[]) ORDER BY user_id FOR UPDATE",[ids]);
    if(wallets.rowCount!==2)error(409,"WALLET_UNAVAILABLE","Wallet unavailable.");
    const buyer=wallets.rows.find(x=>x.user_id===req.account.id);
    if(!buyer.is_infinite && Number(buyer.balance_nx)<Number(a.price_nx))error(409,"INSUFFICIENT_NX","Not enough NX.");
    const tx=await c.query("INSERT INTO nx_transactions(idempotency_key,actor_id,reason,related_object_id) VALUES($1,$2,'asset_purchase',$3) RETURNING id",[key,req.account.id,a.id]);
    await c.query("INSERT INTO nx_ledger_entries(transaction_id,user_id,delta_nx) VALUES($1,$2,$3),($1,$4,$5)",[tx.rows[0].id,req.account.id,-Number(a.price_nx),a.creator_id,Number(a.price_nx)]);
    await c.query("INSERT INTO marketplace_purchases(buyer_id,asset_id,transaction_id) VALUES($1,$2,$3)",[req.account.id,a.id,tx.rows[0].id]);
    await c.query("COMMIT");return {owned:true,asset_id:a.id,paid_nx:Number(a.price_nx)};
  }catch(e){await c.query("ROLLBACK");if(e.code==="23505")error(409,"PURCHASE_REPLAY","This idempotency key has already been used.");throw e;}finally{c.release();}
});

app.get("/api/v1/economy/wallet",{preHandler:auth},async req=>{
  const w=await pool.query("SELECT CASE WHEN is_infinite THEN NULL ELSE balance_nx END AS balance_nx,is_infinite,updated_at FROM nx_wallets WHERE user_id=$1",[req.account.id]);
  const h=await pool.query("SELECT e.delta_nx,e.created_at,t.reason FROM nx_ledger_entries e JOIN nx_transactions t ON t.id=e.transaction_id WHERE e.user_id=$1 ORDER BY e.id DESC LIMIT 30",[req.account.id]);
  return {wallet:w.rows[0],recent_entries:h.rows};
});
app.post("/api/v1/economy/transfers",{preHandler:auth},async req=>{
  const b=req.body||{},key=req.headers["idempotency-key"];
  if(typeof b.recipient!=="string" || b.recipient.trim().length<3 || b.recipient.length>24
      || !Number.isSafeInteger(b.amount) || b.amount<1 || b.amount>1000000
      || typeof key!=="string" || key.length<8 || key.length>128)
    error(400,"INVALID_TRANSFER","Recipient, 1–1,000,000 NX and Idempotency-Key are required.");
  const c=await pool.connect();
  try {
    await c.query("BEGIN");
    const u=await c.query("SELECT id,username FROM users WHERE lower(username)=lower($1) AND status='active'",[b.recipient.trim()]);
    if(!u.rowCount) error(404,"RECIPIENT_NOT_FOUND","Recipient not found.");
    const target=u.rows[0].id;
    if(target===req.account.id) error(400,"SELF_TRANSFER","You cannot donate Nexus to yourself.");
    const replay=await c.query(
      "SELECT t.id,e.delta_nx FROM nx_transactions t JOIN nx_ledger_entries e ON e.transaction_id=t.id AND e.user_id=$3 WHERE t.idempotency_key=$1 AND t.actor_id=$2 AND t.reason='player_transfer' AND t.related_object_id=$3",
      [key,req.account.id,target]
    );
    if(replay.rowCount){
      if(Number(replay.rows[0].delta_nx)!==b.amount) error(409,"IDEMPOTENCY_REPLAY","This Idempotency-Key was already used for a different amount.");
      await c.query("COMMIT");
      return {ok:true,replayed:true,amount_nx:b.amount,recipient:u.rows[0].username,audit_transaction_id:replay.rows[0].id};
    }
    const ids=[req.account.id,target].sort();
    const w=await c.query("SELECT user_id,balance_nx,is_infinite FROM nx_wallets WHERE user_id=ANY($1::uuid[]) ORDER BY user_id FOR UPDATE",[ids]);
    if(w.rowCount!==2) error(409,"WALLET_UNAVAILABLE","Wallet is unavailable.");
    const own=w.rows.find(x=>x.user_id===req.account.id);
    if(!own.is_infinite && Number(own.balance_nx)<b.amount) error(409,"INSUFFICIENT_NX","Not enough NX.");
    const tx=await c.query("INSERT INTO nx_transactions(idempotency_key,actor_id,reason,related_object_id) VALUES($1,$2,'player_transfer',$3) RETURNING id",[key,req.account.id,target]);
    await c.query("INSERT INTO nx_ledger_entries(transaction_id,user_id,delta_nx) VALUES($1,$2,$3),($1,$4,$5)",[tx.rows[0].id,req.account.id,-b.amount,target,b.amount]);
    await c.query("COMMIT");
    return {ok:true,amount_nx:b.amount,recipient:u.rows[0].username,audit_transaction_id:tx.rows[0].id};
  } catch(e) {
    await c.query("ROLLBACK");
    if(e.code==="23505") {
      const replay=await pool.query(
        "SELECT t.id,e.delta_nx,u.username FROM nx_transactions t JOIN users u ON u.id=t.related_object_id JOIN nx_ledger_entries e ON e.transaction_id=t.id AND e.user_id=u.id WHERE t.idempotency_key=$1 AND t.actor_id=$2 AND t.reason='player_transfer' AND lower(u.username)=lower($3)",
        [key,req.account.id,b.recipient.trim()]
      );
      if(replay.rowCount && Number(replay.rows[0].delta_nx)===b.amount)
        return {ok:true,replayed:true,amount_nx:b.amount,recipient:b.recipient,audit_transaction_id:replay.rows[0].id};
      error(409,"IDEMPOTENCY_REPLAY","This Idempotency-Key has already been used.");
    }
    throw e;
  } finally { c.release(); }
});
app.post("/api/v1/admin/nx/grants",{preHandler:role("administrator")},async req=>{
  const b=req.body||{},key=req.headers["idempotency-key"];
  if(typeof b.recipient!=="string" || !Number.isSafeInteger(b.amount) || b.amount<1 || b.amount>1000000 || typeof key!=="string" || key.length<8 || key.length>128)error(400,"INVALID_GRANT","Recipient, 1–1,000,000 NX and Idempotency-Key are required.");
  const c=await pool.connect();
  try{
    await c.query("BEGIN");
    const target=await c.query("SELECT id FROM users WHERE lower(username)=lower($1) AND status='active'",[b.recipient]);
    if(!target.rowCount)error(404,"RECIPIENT_NOT_FOUND","Recipient not found.");
    const treasuryId="00000000-0000-4000-8000-000000000099",targetId=target.rows[0].id;
    const ids=[treasuryId,targetId].sort();
    const wallets=await c.query("SELECT user_id,balance_nx FROM nx_wallets WHERE user_id=ANY($1::uuid[]) ORDER BY user_id FOR UPDATE",[ids]);
    if(wallets.rowCount!==2)error(409,"WALLET_UNAVAILABLE","Wallet unavailable.");
    if(Number(wallets.rows.find(x=>x.user_id===treasuryId).balance_nx)<b.amount)error(409,"TREASURY_LIMIT","Promotional treasury is insufficient.");
    const tx=await c.query("INSERT INTO nx_transactions(idempotency_key,actor_id,reason,related_object_id) VALUES($1,$2,'admin_nx_grant',$3) RETURNING id",[key,req.account.id,targetId]);
    await c.query("INSERT INTO nx_ledger_entries(transaction_id,user_id,delta_nx) VALUES($1,$2,$3),($1,$4,$5)",[tx.rows[0].id,treasuryId,-b.amount,targetId,b.amount]);
    await c.query("COMMIT");return {ok:true,recipient:b.recipient,granted_nx:b.amount,audit_transaction_id:tx.rows[0].id};
  }catch(e){await c.query("ROLLBACK");if(e.code==="23505")error(409,"IDEMPOTENCY_REPLAY","This Idempotency-Key has already been used.");throw e;}finally{c.release();}
});
app.post("/api/v1/economy/gifts",{preHandler:role("administrator")},async req=>{
  const b=req.body||{},key=req.headers["idempotency-key"];
  if(typeof b.recipient!=="string" || !Number.isSafeInteger(b.amount) || b.amount<1 || b.amount>10000 || typeof key!=="string" || key.length<8 || key.length>128)
    error(400,"INVALID_GIFT","Recipient, 1–10,000 NX and Idempotency-Key are required.");
  const c=await pool.connect();
  try {
    await c.query("BEGIN");
    const u=await c.query("SELECT id FROM users WHERE lower(username)=lower($1) AND status='active'",[b.recipient]);
    if(!u.rowCount) error(404,"RECIPIENT_NOT_FOUND","Recipient not found.");
    const target=u.rows[0].id;
    if(target===req.account.id) error(400,"SELF_GIFT","You cannot gift yourself.");
    const ids=[req.account.id,target].sort();
    const w=await c.query("SELECT user_id,balance_nx FROM nx_wallets WHERE user_id=ANY($1::uuid[]) ORDER BY user_id FOR UPDATE",[ids]);
    if(w.rowCount!==2) error(409,"WALLET_UNAVAILABLE","Wallet is unavailable.");
    const own=w.rows.find(x=>x.user_id===req.account.id);
    if(Number(own.balance_nx)<b.amount) error(409,"INSUFFICIENT_NX","Not enough NX.");
    const tx=await c.query("INSERT INTO nx_transactions(idempotency_key,actor_id,reason,related_object_id) VALUES($1,$2,'gift',$3) RETURNING id",[key,req.account.id,target]);
    await c.query("INSERT INTO nx_ledger_entries(transaction_id,user_id,delta_nx) VALUES($1,$2,$3),($1,$4,$5)",[tx.rows[0].id,req.account.id,-b.amount,target,b.amount]);
    await c.query("COMMIT");
    return {ok:true,amount_nx:b.amount,recipient:b.recipient,audit_transaction_id:tx.rows[0].id};
  } catch(e) {
    await c.query("ROLLBACK");
    if(e.code==="23505") error(409,"IDEMPOTENCY_REPLAY","This Idempotency-Key has already been used.");
    throw e;
  } finally { c.release(); }
});
app.post("/api/v1/admin/events",{preHandler:role("administrator")},async req=>{
  const b=req.body||{},start=new Date(b.starts_at),end=new Date(b.ends_at),judgingEnd=new Date(b.judging_ends_at||new Date(end.getTime()+15*86400000));
  let timezoneValid=true;try{new Intl.DateTimeFormat("en-US",{timeZone:b.timezone}).format(new Date());}catch{timezoneValid=false;}
  if(typeof b.title!=="string" || b.title.trim().length<3 || b.title.length>100 || typeof b.timezone!=="string" || !timezoneValid || !Number.isFinite(start.getTime()) || !Number.isFinite(end.getTime()) || end<=start || !Number.isFinite(judgingEnd.getTime()) || judgingEnd<=end || !Number.isSafeInteger(b.reward_pool_nx) || b.reward_pool_nx<0 || b.reward_pool_nx>100000000)error(400,"INVALID_EVENT","Title, timezone, dates and a valid reward pool are required.");
  const r=await pool.query("INSERT INTO community_events(title,rules,timezone,starts_at,ends_at,judging_ends_at,reward_pool_nx,created_by) VALUES($1,$2::jsonb,$3,$4,$5,$6,$7,$8) RETURNING *",[b.title.trim(),JSON.stringify(b.rules||{}),b.timezone,start,end,judgingEnd,b.reward_pool_nx,req.account.id]);
  return {event:r.rows[0]};
});
app.post("/api/v1/admin/events/:id/judging",{preHandler:role("moderator","administrator")},async req=>{
  const b=req.body||{};
  if(typeof b.entry_id!=="string" || typeof b.score!=="number" || !Number.isFinite(b.score) || b.score<0 || b.score>1000)error(400,"INVALID_SCORE","Entry ID and a score from 0 to 1000 are required.");
  const event=await pool.query("SELECT id,ends_at,judging_ends_at,finalized_at FROM community_events WHERE id=$1",[req.params.id]);
  if(!event.rowCount || event.rows[0].finalized_at || new Date(event.rows[0].ends_at)>new Date() || !event.rows[0].judging_ends_at || new Date(event.rows[0].judging_ends_at)<=new Date())error(409,"JUDGING_CLOSED","Judging opens after the event ends and before finalization.");
  const entry=await pool.query("SELECT id FROM event_entries WHERE id=$1 AND event_id=$2",[b.entry_id,req.params.id]);
  if(!entry.rowCount)error(404,"ENTRY_NOT_FOUND","Event entry not found.");
  try{const r=await pool.query("INSERT INTO event_judging(event_id,entry_id,judge_id,score,notes) VALUES($1,$2,$3,$4,$5) RETURNING id,score",[req.params.id,b.entry_id,req.account.id,b.score,String(b.notes||"").slice(0,1000)]);return {judging:r.rows[0]};}
  catch(e){if(e.code==="23505")error(409,"ALREADY_JUDGED","You have already scored this entry.");throw e;}
});
app.post("/api/v1/admin/events/:id/finalize",{preHandler:role("administrator")},async req=>{
  const c=await pool.connect();
  try{
    await c.query("BEGIN");
    const event=await c.query("SELECT id,reward_pool_nx,ends_at,judging_ends_at,finalized_at FROM community_events WHERE id=$1 FOR UPDATE",[req.params.id]);
    if(!event.rowCount)error(404,"EVENT_NOT_FOUND","Event not found.");
    const ev=event.rows[0];if(ev.finalized_at)error(409,"EVENT_FINALIZED","Event was already finalized.");
    if(!ev.judging_ends_at || new Date(ev.judging_ends_at)>new Date())error(409,"JUDGING_NOT_ENDED","Contest rewards cannot be finalized before the 15-day judging period ends.");
    const scores=await c.query("SELECT e.id,e.creator_id,COALESCE(SUM(j.score),0)::numeric AS total_score FROM event_entries e LEFT JOIN event_judging j ON j.entry_id=e.id WHERE e.event_id=$1 GROUP BY e.id,e.creator_id HAVING COALESCE(SUM(j.score),0)>0 ORDER BY total_score DESC,e.id",[req.params.id]);
    if(!scores.rowCount)error(409,"NO_SCORES","At least one entry must receive a score.");
    const poolAmount=BigInt(ev.reward_pool_nx), total=scores.rows.reduce((n,x)=>n+BigInt(Math.round(Number(x.total_score)*100)),0n);
    const awards=scores.rows.map(x=>({entry:x.id,user:x.creator_id,score:BigInt(Math.round(Number(x.total_score)*100)),reward:0n,remainder:0n}));
    let allocated=0n;
    for(const a of awards){const numerator=poolAmount*a.score;a.reward=numerator/total;a.remainder=numerator%total;allocated+=a.reward;}
    let left=poolAmount-allocated;
    awards.sort((a,b)=>a.remainder===b.remainder?String(a.entry).localeCompare(String(b.entry)):(a.remainder>b.remainder?-1:1));
    for(let i=0;left>0n;i++,left--)awards[i%awards.length].reward++;
    const treasuryId="00000000-0000-4000-8000-000000000099";
    const users=[...new Set([treasuryId,...awards.map(x=>x.user)])].sort();
    const wallets=await c.query("SELECT user_id,balance_nx FROM nx_wallets WHERE user_id=ANY($1::uuid[]) ORDER BY user_id FOR UPDATE",[users]);
    if(wallets.rowCount!==users.length)error(409,"WALLET_UNAVAILABLE","A reward wallet is unavailable.");
    if(BigInt(wallets.rows.find(x=>x.user_id===treasuryId).balance_nx)<poolAmount)error(409,"TREASURY_LIMIT","Promotional treasury cannot fund this event.");
    for(const a of awards){
      if(a.reward===0n)continue;
      const tx=await c.query("INSERT INTO nx_transactions(idempotency_key,actor_id,reason,related_object_id) VALUES($1,$2,'event_reward',$3) RETURNING id",["event:"+req.params.id+":"+a.entry,req.account.id,a.entry]);
      await c.query("INSERT INTO nx_ledger_entries(transaction_id,user_id,delta_nx) VALUES($1,$2,$3),($1,$4,$5)",[tx.rows[0].id,treasuryId,(-a.reward).toString(),a.user,a.reward.toString()]);
      await c.query("UPDATE event_entries SET reward_transaction_id=$1 WHERE id=$2",[tx.rows[0].id,a.entry]);
    }
    await c.query("UPDATE community_events SET finalized_at=now() WHERE id=$1",[req.params.id]);
    await c.query("COMMIT");
    return {event_id:req.params.id,finalized:true,rewards:awards.map(a=>({entry_id:a.entry,user_id:a.user,reward_nx:a.reward.toString()}))};
  }catch(e){await c.query("ROLLBACK");throw e;}finally{c.release();}
});
app.get("/api/v1/events",async()=>{const r=await pool.query("SELECT id,title,rules,timezone,starts_at,ends_at,judging_ends_at,reward_pool_nx,finalized_at FROM community_events ORDER BY starts_at LIMIT 50");return {items:r.rows};});
app.get("/api/v1/events/:id/results",async req=>{
  const e=await pool.query("SELECT id,title,reward_pool_nx,finalized_at FROM community_events WHERE id=$1",[req.params.id]);
  if(!e.rowCount)error(404,"EVENT_NOT_FOUND","Event not found.");
  if(!e.rows[0].finalized_at)return {event:e.rows[0],finalized:false,results:[]};
  const scores=await pool.query("SELECT en.id,en.creator_id,u.username,COALESCE(SUM(j.score),0)::numeric AS score,en.reward_transaction_id FROM event_entries en JOIN users u ON u.id=en.creator_id LEFT JOIN event_judging j ON j.entry_id=en.id WHERE en.event_id=$1 GROUP BY en.id,en.creator_id,u.username,en.reward_transaction_id ORDER BY score DESC,en.id",[req.params.id]);
  return {event:e.rows[0],finalized:true,results:scores.rows};
});
app.post("/api/v1/events/:id/entries",{preHandler:auth},async req=>{
  const sid=req.body?.submission_id; if(typeof sid!=="string") error(400,"SUBMISSION_REQUIRED","Submission ID is required.");
  const e=await pool.query("SELECT id FROM community_events WHERE id=$1 AND starts_at<=now() AND ends_at>now()",[req.params.id]); if(!e.rowCount) error(409,"EVENT_NOT_OPEN","Event is not accepting entries.");
  const s=await pool.query("SELECT id FROM submissions WHERE id=$1 AND creator_id=$2 AND state IN ('approved','published')",[sid,req.account.id]); if(!s.rowCount) error(403,"SUBMISSION_NOT_ELIGIBLE","Only your approved submissions can enter.");
  try {const r=await pool.query("INSERT INTO event_entries(event_id,creator_id,submission_id) VALUES($1,$2,$3) RETURNING *",[req.params.id,req.account.id,sid]);return {entry:r.rows[0]};} catch(e){if(e.code==="23505") error(409,"ALREADY_ENTERED","Already entered.");throw e;}
});
app.get("/api/v1/games/:id/cloud-save",{preHandler:auth},async req=>{
  const g=await pool.query("SELECT id,creator_id,price_nx FROM published_games WHERE id=$1 AND visibility='public'",[req.params.id]);
  if(!g.rowCount)error(404,"GAME_NOT_FOUND","Game not found.");
  if(Number(g.rows[0].price_nx)>0&&g.rows[0].creator_id!==req.account.id){
    const owned=await pool.query("SELECT id FROM game_purchases WHERE buyer_id=$1 AND game_id=$2",[req.account.id,req.params.id]);
    if(!owned.rowCount)error(403,"PURCHASE_REQUIRED","Purchase this game to access its cloud save.");
  }
  const r=await pool.query("SELECT save_data,revision,updated_at FROM game_cloud_saves WHERE user_id=$1 AND game_id=$2",[req.account.id,req.params.id]);
  return {save:r.rows[0]||null};
});
app.put("/api/v1/games/:id/cloud-save",{preHandler:auth},async req=>{
  const b=req.body||{};
  if(!b.save_data || typeof b.save_data!=="object" || Array.isArray(b.save_data) || !Number.isSafeInteger(b.expected_revision) || b.expected_revision<0)error(400,"INVALID_CLOUD_SAVE","Save data object and expected_revision are required.");
  const serialized=JSON.stringify(b.save_data);
  if(Buffer.byteLength(serialized,"utf8")>32768)error(413,"CLOUD_SAVE_TOO_LARGE","Cloud save must be 32 KB or smaller.");
  const g=await pool.query("SELECT id,creator_id,price_nx FROM published_games WHERE id=$1 AND visibility='public'",[req.params.id]);
  if(!g.rowCount)error(404,"GAME_NOT_FOUND","Game not found.");
  if(Number(g.rows[0].price_nx)>0&&g.rows[0].creator_id!==req.account.id){
    const owned=await pool.query("SELECT id FROM game_purchases WHERE buyer_id=$1 AND game_id=$2",[req.account.id,req.params.id]);
    if(!owned.rowCount)error(403,"PURCHASE_REQUIRED","Purchase this game to use cloud saves.");
  }
  const r=await pool.query("INSERT INTO game_cloud_saves(user_id,game_id,save_data,revision) SELECT $1,$2,$3::jsonb,1 WHERE $4=0 ON CONFLICT(user_id,game_id) DO UPDATE SET save_data=EXCLUDED.save_data,revision=game_cloud_saves.revision+1,updated_at=now() WHERE game_cloud_saves.revision=$4 RETURNING revision,updated_at",[req.account.id,req.params.id,serialized,b.expected_revision]);
  if(!r.rowCount)error(409,"SAVE_REVISION_CONFLICT","Cloud save changed on another device; reload before saving again.");
  return {revision:r.rows[0].revision,updated_at:r.rows[0].updated_at};
});
app.post("/api/v1/catalog/games/:id/rooms",{preHandler:auth},async req=>{
  const max=Number(req.body?.max_players||4);
  if(!Number.isInteger(max)||max<2||max>8)error(400,"INVALID_ROOM_SIZE","Room size must be 2–8 players.");
  const g=await pool.query("SELECT id,creator_id,price_nx FROM published_games WHERE id=$1 AND visibility='public'",[req.params.id]);
  if(!g.rowCount)error(404,"GAME_NOT_FOUND","Game not found.");
  if(Number(g.rows[0].price_nx)>0&&g.rows[0].creator_id!==req.account.id){
    const owned=await pool.query("SELECT id FROM game_purchases WHERE buyer_id=$1 AND game_id=$2",[req.account.id,req.params.id]);
    if(!owned.rowCount)error(403,"PURCHASE_REQUIRED","Purchase this game before hosting a room.");
  }
  const code=randomBytes(4).toString("hex").toUpperCase();
  const c=await pool.connect();
  try{await c.query("BEGIN");
    const r=await c.query("INSERT INTO game_rooms(game_id,host_id,join_code,max_players) VALUES($1,$2,$3,$4) RETURNING *",[req.params.id,req.account.id,code,max]);
    await c.query("INSERT INTO game_room_players(room_id,user_id) VALUES($1,$2)",[r.rows[0].id,req.account.id]);
    await c.query("COMMIT");return {room:r.rows[0],join_code:code};
  }catch(e){await c.query("ROLLBACK");throw e;}finally{c.release();}
});
app.post("/api/v1/game-rooms/join",{preHandler:auth},async req=>{
  const code=String(req.body?.join_code||"").toUpperCase();
  if(!/^[A-F0-9]{8}$/.test(code))error(400,"INVALID_JOIN_CODE","Enter a valid room code.");
  const c=await pool.connect();
  try{await c.query("BEGIN");
    const r=await c.query("SELECT r.*,g.price_nx,g.creator_id FROM game_rooms r JOIN published_games g ON g.id=r.game_id WHERE r.join_code=$1 AND r.status IN ('waiting','running') FOR UPDATE",[code]);
    if(!r.rowCount)error(404,"ROOM_NOT_FOUND","Room not found.");
    const room=r.rows[0];
    if(Number(room.price_nx)>0&&room.creator_id!==req.account.id){
      const owned=await c.query("SELECT id FROM game_purchases WHERE buyer_id=$1 AND game_id=$2",[req.account.id,room.game_id]);
      if(!owned.rowCount)error(403,"PURCHASE_REQUIRED","Purchase this game before joining.");
    }
    const count=await c.query("SELECT COUNT(*)::int AS n FROM game_room_players WHERE room_id=$1",[room.id]);
    const existing=await c.query("SELECT user_id FROM game_room_players WHERE room_id=$1 AND user_id=$2",[room.id,req.account.id]);
    if(!existing.rowCount&&count.rows[0].n>=room.max_players)error(409,"ROOM_FULL","This room is full.");
    await c.query("INSERT INTO game_room_players(room_id,user_id) VALUES($1,$2) ON CONFLICT(room_id,user_id) DO NOTHING",[room.id,req.account.id]);
    await c.query("COMMIT");return {room_id:room.id,game_id:room.game_id,status:room.status};
  }catch(e){await c.query("ROLLBACK");throw e;}finally{c.release();}
});
app.get("/api/v1/game-rooms/:id",{preHandler:auth},async req=>{
  const member=await pool.query("SELECT 1 FROM game_room_players WHERE room_id=$1 AND user_id=$2",[req.params.id,req.account.id]);
  if(!member.rowCount)error(403,"ROOM_MEMBERSHIP_REQUIRED","Join this room first.");
  const r=await pool.query("SELECT r.id,r.game_id,r.host_id,r.join_code,r.max_players,r.status,r.created_at,u.username AS host FROM game_rooms r JOIN users u ON u.id=r.host_id WHERE r.id=$1",[req.params.id]);
  if(!r.rowCount)error(404,"ROOM_NOT_FOUND","Room not found.");
  const players=await pool.query("SELECT u.id,u.username,p.is_connected FROM game_room_players p JOIN users u ON u.id=p.user_id WHERE p.room_id=$1 ORDER BY p.joined_at",[req.params.id]);
  return {room:r.rows[0],players:players.rows};
});
app.post("/api/v1/game-rooms/:id/start",{preHandler:auth},async req=>{
  const r=await pool.query("UPDATE game_rooms SET status='running' WHERE id=$1 AND host_id=$2 AND status='waiting' RETURNING id,status",[req.params.id,req.account.id]);
  if(!r.rowCount)error(409,"ROOM_CANNOT_START","Only the host can start a waiting room.");return {room:r.rows[0]};
});
app.post("/api/v1/game-rooms/:id/close",{preHandler:auth},async req=>{
  const r=await pool.query("UPDATE game_rooms SET status='closed',closed_at=now() WHERE id=$1 AND host_id=$2 AND status<>'closed' RETURNING id,status",[req.params.id,req.account.id]);
  if(!r.rowCount)error(404,"ROOM_NOT_FOUND","Room not found or you are not its host.");return {room:r.rows[0]};
});
app.get("/api/v1/game-rooms/:id/ws",{websocket:true,preHandler:auth},async(socket,req)=>{
  const roomId=req.params.id,userId=req.account.id;
  const membership=await pool.query("SELECT r.status FROM game_room_players p JOIN game_rooms r ON r.id=p.room_id WHERE p.room_id=$1 AND p.user_id=$2",[roomId,userId]);
  if(!membership.rowCount||membership.rows[0].status==="closed"){socket.close(1008,"Join an active room first.");return;}
  if(!roomSockets.has(roomId))roomSockets.set(roomId,new Set());
  const peers=roomSockets.get(roomId);peers.add(socket);
  await pool.query("UPDATE game_room_players SET is_connected=true,last_seen_at=now() WHERE room_id=$1 AND user_id=$2",[roomId,userId]);
  const hello=JSON.stringify({type:"joined",room_id:roomId,user_id:userId});
  socket.send(hello);
  let windowStart=Date.now(),messageCount=0;
  socket.on("message",async raw=>{
    try{
      const now=Date.now();if(now-windowStart>1000){windowStart=now;messageCount=0;}messageCount++;
      if(messageCount>20||raw.length>4096){socket.close(1008,"Message rate or size limit exceeded.");return;}
      const message=JSON.parse(raw.toString());
      if(!message||!["input","chat"].includes(message.type))return;
      if(message.type==="chat"&&(typeof message.text!=="string"||message.text.length>200))return;
      const payload=message.type==="chat"?{text:message.text}:{data:message.data??{}};
      const event=await pool.query("INSERT INTO game_room_events(room_id,user_id,event_type,payload) VALUES($1,$2,$3,$4::jsonb) RETURNING id,created_at",[roomId,userId,message.type,JSON.stringify(payload)]);
      const packet=JSON.stringify({type:message.type,room_id:roomId,user_id:userId,event_id:event.rows[0].id,created_at:event.rows[0].created_at,...payload});
      for(const peer of peers){if(peer.readyState===1)peer.send(packet);}
      await pool.query("UPDATE game_room_players SET last_seen_at=now() WHERE room_id=$1 AND user_id=$2",[roomId,userId]);
    }catch(e){req.log.warn({err:e},"Rejected malformed game room message");}
  });
  socket.on("close",async()=>{
    peers.delete(socket);if(peers.size===0)roomSockets.delete(roomId);
    await pool.query("UPDATE game_room_players SET is_connected=false,last_seen_at=now() WHERE room_id=$1 AND user_id=$2",[roomId,userId]).catch(()=>{});
  });
});
app.get("/api/v1/friends",{preHandler:auth},async req=>{
  const r=await pool.query("SELECT u.id,u.username FROM friendships f JOIN users u ON u.id=CASE WHEN f.user_a=$1 THEN f.user_b ELSE f.user_a END WHERE (f.user_a=$1 OR f.user_b=$1) AND f.status='accepted' ORDER BY u.username",[req.account.id]);return {items:r.rows};
});
app.post("/api/v1/friends/:username/accept",{preHandler:auth},async req=>{
  const other=await pool.query("SELECT id FROM users WHERE lower(username)=lower($1) AND status='active'",[req.params.username]);
  if(!other.rowCount) error(404,"USER_NOT_FOUND","Player not found.");
  const ids=[req.account.id,other.rows[0].id].sort();
  const r=await pool.query("UPDATE friendships SET status='accepted' WHERE user_a=$1 AND user_b=$2 AND requested_by<>$3 RETURNING status",[ids[0],ids[1],req.account.id]);
  if(!r.rowCount) error(404,"FRIEND_REQUEST_NOT_FOUND","No incoming friend request was found.");
  return {status:"accepted"};
});
app.post("/api/v1/friends/:username",{preHandler:auth},async req=>{
  const u=await pool.query("SELECT id FROM users WHERE lower(username)=lower($1) AND status='active'",[req.params.username]); if(!u.rowCount) error(404,"USER_NOT_FOUND","Player not found.");
  const other=u.rows[0].id;if(other===req.account.id) error(400,"SELF_FRIEND","Cannot add yourself.");
  const ids=[req.account.id,other].sort();const r=await pool.query("INSERT INTO friendships(user_a,user_b,requested_by,status) VALUES($1,$2,$3,'pending') ON CONFLICT(user_a,user_b) DO UPDATE SET requested_by=EXCLUDED.requested_by,status='pending' RETURNING status",[ids[0],ids[1],req.account.id]);return {status:r.rows[0].status};
});

await app.listen({host:process.env.HOST||"0.0.0.0",port:Number(process.env.PORT||8080)});
