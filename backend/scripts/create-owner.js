import pg from "pg";
import argon2 from "argon2";

const { Pool } = pg;
const databaseUrl = process.env.DATABASE_URL;
const email = process.env.NEXORA_OWNER_EMAIL?.trim().toLowerCase();
const password = process.env.NEXORA_OWNER_PASSWORD;

if (!databaseUrl || !email || !password) {
  throw new Error("Set DATABASE_URL, NEXORA_OWNER_EMAIL and NEXORA_OWNER_PASSWORD in the private operator environment.");
}
if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || email.length > 254) {
  throw new Error("NEXORA_OWNER_EMAIL must be a valid email address.");
}
if (password.length < 12 || password.length > 128) {
  throw new Error("NEXORA_OWNER_PASSWORD must contain 12–128 characters.");
}

const pool = new Pool({ connectionString: databaseUrl, max: 1 });
const client = await pool.connect();
try {
  await client.query("BEGIN");
  const existing = await client.query(
    "SELECT id FROM users WHERE lower(username)=lower($1) OR lower(email)=lower($2) FOR UPDATE",
    ["xavrx", email]
  );
  if (existing.rowCount) throw new Error("The owner username or email already exists. No account was changed.");

  const hash = await argon2.hash(password, { type: argon2.argon2id });
  const user = await client.query(
    "INSERT INTO users(username,email,password_hash,role,status) VALUES('xavrx',$1,$2,'administrator','active') RETURNING id,username,role",
    [email, hash]
  );
  await client.query("INSERT INTO nx_wallets(user_id,balance_nx,is_infinite) VALUES($1,0,TRUE)", [user.rows[0].id]);
  await client.query("COMMIT");
  process.stdout.write("Created the private Nexora owner account: xavrx (administrator).\n");
} catch (error) {
  await client.query("ROLLBACK");
  throw error;
} finally {
  client.release();
  await pool.end();
}
