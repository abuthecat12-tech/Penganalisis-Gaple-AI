import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';

function loadEnv(){
  try{for(const line of fs.readFileSync(path.resolve('.env'),'utf8').split(/\r?\n/)){const m=line.match(/^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$/);if(m&&!process.env[m[1]])process.env[m[1]]=m[2].replace(/^['"]|['"]$/g,'')}}catch{}
}
loadEnv();
const PORT=Number(process.env.PORT||process.env.GAPLE_PORT||8081);
const API=(process.env.FREELLMAPI_BASE_URL||'').replace(/\/$/,'');
const KEY=process.env.FREELLMAPI_API_KEY||'';
const headers={'Access-Control-Allow-Origin':'*','Access-Control-Allow-Methods':'POST, OPTIONS','Access-Control-Allow-Headers':'Content-Type'};
const send=(res,status,data)=>{res.writeHead(status,{...headers,'Content-Type':'application/json; charset=utf-8'});res.end(JSON.stringify(data))};
function readBody(req){return new Promise((resolve,reject)=>{let raw='',size=0;req.on('data',c=>{size+=c.length;if(size>12*1024*1024){reject(new Error('Gambar terlalu besar (maksimum 12 MB).'));req.destroy();return}raw+=c});req.on('end',()=>{try{resolve(JSON.parse(raw||'{}'))}catch{reject(new Error('JSON tidak valid.'))}});req.on('error',reject)})}
function extractJson(content){
  const text=Array.isArray(content)?content.map(x=>x.text||'').join('\n'):String(content||'');
  const clean=text.replace(/```(?:json)?/gi,'').replace(/```/g,'').trim();
  const a=clean.indexOf('{'),b=clean.lastIndexOf('}');
  if(a<0||b<a)throw new Error('AI tidak mengembalikan JSON yang bisa dibaca.');
  return JSON.parse(clean.slice(a,b+1));
}
async function analyze(image,mode){
  if(!KEY)throw new Error('FREELLMAPI_API_KEY belum diatur di file .env.');
  const prompt=mode==='screen'
    ? 'Kamu adalah pembaca papan permainan domino gaple double-six. Analisis tangkapan layar permainan. Baca HANYA kartu domino yang jelas berada di RANTAI PAPAN permainan (kartu yang sudah dimainkan), jangan baca kartu tangan pemain, skor, angka UI, ikon, avatar, tombol, atau teks. Urutkan kartu papan dari ujung kiri ke ujung kanan sesuai rantai yang terlihat. Setiap kartu adalah [jumlah titik sisi kiri, jumlah titik sisi kanan], masing-masing 0 sampai 6. Jangan menebak kartu buram/tertutup. Jika tidak yakin, abaikan. Balas JSON saja: {"tiles":[[a,b],[c,d]],"uncertain":0,"note":"keterangan singkat"}. Jika papan tidak terlihat, tiles harus [].'
    : 'Kamu adalah pembaca kartu domino gaple double-six. Identifikasi kartu fisik yang ada di tangan pemain dan terlihat jelas. Hitung titik pada kedua belah kartu satu per satu. Abaikan kartu papan, skor, ikon, angka UI, dan objek yang bukan kartu. Jangan menebak; kartu tidak jelas masukkan ke ragu. Balas JSON saja: {"tiles":[[a,b]],"ragu":[[c,d]]}. Semua angka 0 sampai 6.';
  const response=await fetch(API+'/v1/chat/completions',{method:'POST',headers:{'Authorization':'Bearer '+KEY,'Content-Type':'application/json'},body:JSON.stringify({model:'auto',temperature:0.1,max_tokens:700,messages:[{role:'user',content:[{type:'text',text:prompt},{type:'image_url',image_url:{url:image,detail:'high'}}]}]})});
  const raw=await response.text();
  if(!response.ok)throw new Error('FreeLLMAPI '+response.status+': '+raw.slice(0,400));
  const data=JSON.parse(raw),parsed=extractJson(data.choices?.[0]?.message?.content);
  const valid=list=>Array.isArray(list)?list.filter(t=>Array.isArray(t)&&t.length>=2&&Number.isInteger(+t[0])&&Number.isInteger(+t[1])&&+t[0]>=0&&+t[0]<=6&&+t[1]>=0&&+t[1]<=6).map(t=>[+t[0],+t[1]]):[];
  return {tiles:valid(parsed.tiles),ragu:valid(parsed.ragu),note:String(parsed.note||'').slice(0,240),uncertain:Number(parsed.uncertain)||0};
}

const CHAT_SYSTEM='Kamu adalah asisten pendamping permainan Gaple double-six berbahasa Indonesia. Jawab singkat, jelas, ramah, seperti asisten suara. Gunakan hanya data papan, kartu tangan, dan giliran yang diberikan; jangan mengarang kartu lawan atau menjamin kemenangan. Berikan saran langkah beserta alasan singkat. Jika data kurang, jelaskan keterbatasannya.';
async function assistantReply(body){
 if(!KEY)throw new Error('FREELLMAPI_API_KEY belum diatur di file .env.');
 const msg=String(body.message||'').slice(0,1200);if(!msg.trim())throw new Error('Pesan kosong.');
 const context=JSON.stringify(body.context||{}).slice(0,7000);
 const history=Array.isArray(body.history)?body.history.slice(-8).map(x=>({role:x.role==='assistant'?'assistant':'user',content:String(x.content||'').slice(0,1000)})):[];
 const messages=[{role:'system',content:CHAT_SYSTEM},{role:'system',content:'KONTEKS PERMAINAN SAAT INI: '+context},...history,{role:'user',content:msg}];
 const response=await fetch(API+'/v1/chat/completions',{method:'POST',headers:{'Authorization':'Bearer '+KEY,'Content-Type':'application/json'},body:JSON.stringify({model:'auto',temperature:0.35,max_tokens:450,messages})});
 const raw=await response.text();if(!response.ok)throw new Error('FreeLLMAPI '+response.status+': '+raw.slice(0,250));
 const data=JSON.parse(raw),answer=data.choices?.[0]?.message?.content;if(!answer)throw new Error('AI tidak memberikan jawaban.');
 return {answer:String(answer).slice(0,2200)};
}

const server=http.createServer(async(req,res)=>{
  if(req.method==='GET'&&req.url==='/health'){send(res,200,{ok:true,service:'penganalisis-gaple-ai',aiConfigured:Boolean(API&&KEY)});return;}
  if(req.method==='OPTIONS'){res.writeHead(204,headers);res.end();return}
  if(req.method==='POST'&&req.url==='/api/public/assistant'){try{const body=await readBody(req);send(res,200,await assistantReply(body));}catch(e){send(res,500,{error:e.message||'Asisten gagal menjawab.'});}return;}
  const mode=req.url==='/api/public/screen'?'screen':req.url==='/api/public/scan'?'hand':null;
  if(req.method!=='POST'||!mode){send(res,404,{error:'Endpoint tidak ditemukan.'});return}
  try{
    const body=await readBody(req),image=body.image;
    if(typeof image!=='string'||!/^data:image\/(jpeg|jpg|png|webp);base64,[A-Za-z0-9+/=]+$/.test(image)){send(res,400,{error:'Format gambar tidak valid.'});return}
    const result=await analyze(image,mode);send(res,200,result);
  }catch(e){send(res,500,{error:e.message||'Analisis gagal.'})}
});
server.listen(PORT,'0.0.0.0',()=>console.log('Penganalisis Gaple AI aktif pada port '+PORT));
