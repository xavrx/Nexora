import pg from "pg";
const { Pool } = pg;
if (!process.env.DATABASE_URL) throw new Error("DATABASE_URL is required.");
const pool = new Pool({ connectionString: process.env.DATABASE_URL });
const timezone = process.env.NEXORA_EVENT_TIMEZONE || "America/Panama";
const rewardPool = Number(process.env.NEXORA_EVENT_REWARD_POOL_NX || 10000);
const treasuryId = "00000000-0000-4000-8000-000000000099";
function partsAt(date, timeZone) {
  const parts = new Intl.DateTimeFormat("en-CA", {timeZone,year:"numeric",month:"2-digit",day:"2-digit",hour:"2-digit",minute:"2-digit",second:"2-digit",hourCycle:"h23"}).formatToParts(date);
  return Object.fromEntries(parts.filter(x=>x.type!=="literal").map(x=>[x.type,Number(x.value)]));
}
function localMidnightUtc(year,month,day,timeZone) {
  const guess=new Date(Date.UTC(year,month-1,day,0,0,0)),p=partsAt(guess,timeZone);
  return new Date(guess.getTime()+Date.UTC(year,month-1,day,0,0,0)-Date.UTC(p.year,p.month-1,p.day,p.hour,p.minute,p.second));
}
function dateKey(y,m,d){return String(y).padStart(4,"0")+"-"+String(m).padStart(2,"0")+"-"+String(d).padStart(2,"0");}
async function main(){
  if(!Number.isSafeInteger(rewardPool)||rewardPool<0||rewardPool>100000000)throw new Error("Invalid NEXORA_EVENT_REWARD_POOL_NX");
  const now=partsAt(new Date(),timezone),candidates=[];
  for(let offset=0;offset<=1;offset++){
    const mi=now.month-1+offset,y=now.year+Math.floor(mi/12),m=mi%12+1;
    for(const day of [1,15]){const start=localMidnightUtc(y,m,day,timezone);candidates.push({y,m,day,start,key:dateKey(y,m,day)+"@"+timezone});}
  }
  for(const ev of candidates){
    if(ev.start.getTime()<Date.now()-86400000)continue;
    const end=new Date(ev.start.getTime()+15*86400000),judgingEnd=new Date(end.getTime()+15*86400000),title="Nexora Creator Challenge - "+dateKey(ev.y,ev.m,ev.day);
    const rules={format:"creator_challenge",entry_window_days:15,judging_window_days:15,genre_neutral:true,scoring:"proportional_reward_pool",reward_pool_nx:rewardPool};
    await pool.query("INSERT INTO community_events(title,rules,timezone,starts_at,ends_at,judging_ends_at,reward_pool_nx,created_by,recurrence_key) VALUES($1,$2::jsonb,$3,$4,$5,$6,$7,$8,$9) ON CONFLICT (recurrence_key) WHERE recurrence_key IS NOT NULL DO NOTHING",[title,JSON.stringify(rules),timezone,ev.start,end,judgingEnd,rewardPool,treasuryId,ev.key]);
  }
}
try{await main();}finally{await pool.end();}
