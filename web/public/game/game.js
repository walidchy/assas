/* قنع العساس: talk a stubborn night guard into opening a door.
   The page keeps the score and draws the scene; the guard's words come from POST /api/guard. */
{
const $=s=>document.querySelector(s),R=n=>Math.floor(Math.random()*n),pick=a=>a[R(a.length)];
const el=(t,c,x)=>{const e=document.createElement(t);if(c)e.className=c;if(x!=null)e.textContent=x;return e};
const btn=(c,x,f)=>{const b=el('button',c,x);b.type='button';b.onclick=f;return b};
const calm=matchMedia('(prefers-reduced-motion:reduce)').matches,scene=$('#scene'),acts=$('#acts'),NS='http://www.w3.org/2000/svg';

/* ---------- content: doors, words and difficulty live here ---------- */
/* The order of DOORS and their start/max values must match web/lib/doors.js. */
const SIPS=6,LINE_MAX=160;
const HELLO='قدامك 3 ديال البيبان، وعساس واحد راسو قاصح. ختار باب، وقنعو يحل ليك.';
const DOORS=[
 {name:'العمارة',side:'right',level:'الباب الساهل',start:40,max:34,
  icon:'<g fill="none" stroke="currentColor" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"><circle cx="-13" cy="0" r="11"/><path d="M-2 0h27M13 0v10M24 0v8"/></g>',
  set:'الساعة 2 ديال الليل، ونسيتي الساروت فالدار.',
  hi:['شكون هادا فهاد الليل؟ الباب مسدود، وأنا ما كنعرفكش.','الساروت عندك؟ لا؟ إذن الباب حتى هو ما كيعرفكش.'],
  hint:'الليل طويل وهو بوحدو. كيعجبو اللي كيونسو.'},
 {name:'العرس',side:'mid',level:'الباب الواعر',start:25,max:28,
  icon:'<path d="M0-28 22 8H-22Z" stroke="currentColor" stroke-width="6" stroke-linejoin="round"/><circle cx="0" cy="-34" r="5"/><path class="hole" d="M-7-6H7M-13 4H13" stroke-width="4"/><path d="M-28 18h56" stroke="currentColor" stroke-width="8" stroke-linecap="round"/>',
  set:'العرس عامر والماكلة بدات، ولكن ما عندكش العراضة.',
  hi:['نتا من جيهة العريس ولا العروسة؟ ولا من جيهة الماكلة؟','العراضة. بلا عراضة ما كاين لا دخول لا بسطيلة.'],
  hint:'واقف من العصر، وحتى واحد ما جاب ليه ما ياكل.'},
 {name:'التيران',side:'left',level:'الباب القاصح بزاف',start:12,max:24,
  icon:'<circle r="23"/><path class="ink" d="M0-10 10-3 6 9H-6L-10-3Z"/><path class="hole" d="M0-10V-21M10-3 21-7M6 9l7 10M-6 9l-7 10M-10-3-21-7" stroke-width="3.5"/>',
  set:'الماتش بدا، والورقة بقات ليك فالدار.',
  hi:['الورقة. وما تقولش ليا نسيتها، هاد الهضرة سمعتها 40 مرة اليوم.','سامع الغوات؟ حتى أنا غير كنسمعو، وما كنشوف والو. الورقة.'],
  hint:'كيسمع الجمهور كامل، وما كيشوفش الماتش.'}];
const sipsLeft=n=>['سالا الأتاي','بقات جغمة وحدة فالكاس','بقاو جوج جغمات فالكاس'][n]||`باقي فالكاس ${n} ديال الجغمات`;
const inLines=n=>n===1?'بجملة وحدة':n===2?'بجوج جمل':`ب ${n} ديال الجمل`;
const rank=n=>n<3?'لسانك كيذوب الحديد.':n<5?'لسانك حلو.':'عييتي العساس حتى حل ليك.';
const WAIT=['العساس كيجغم الأتاي وكيفكر…','كيشوف فيك من الفوق للتحت…','كيقلب الهضرة فراسو…','دقيقة، كيشوف واش كاين شي حد موراك…'];
const MISS={again:'ما سمعتكش مزيان من هاد الغوات. عاود قولها.',tired:'العساس عيا من الهضرة اليوم. رجع من بعد شوية.',off:'العساس مرتاح دابا، ما كيجاوبش. رجع من بعد.'};
const CTA='العساس ديال بصح كيعس على التطبيقات ديال ولدك حتى يراجع. خلي نمرتك ←';

/* ---------- state ---------- */
const S={won:[0,0,0],muted:false, door:null,trust:0,sips:SIPS,hi:'',log:[],run:0,busy:false,view:null};
let ac=null,typing=0,mouth=0,field=null,said='';
const KEEP='assas.game';
const save=()=>{try{localStorage.setItem(KEEP,JSON.stringify({won:S.won,muted:S.muted}))}catch{}};
try{const d=JSON.parse(localStorage.getItem(KEEP)||'null');if(d){if(Array.isArray(d.won)&&d.won.length===3)S.won=d.won.map(n=>Number(n)||0);S.muted=d.muted===true}}catch{}

/* ---------- drawing ---------- */
$('#stars').innerHTML=Array.from({length:70},(_,i)=>`<circle class="star" cx="${(i*397)%2600-980}" cy="${-52-(i*83)%190}" r="${1.4+(i%3)*.7}"/>`).join('');
$('#lamps').innerHTML=[217.5,422.5].map(x=>`<g transform="translate(${x} 96)"><circle class="glow" r="66"/><circle class="glow" r="38"/><path d="M0-34v12" stroke="#32101b" stroke-width="4"/><path d="M-13-8h26l-4 30H-9Z" fill="#ffd76a"/><path d="M-16-7h32L0-23ZM-10 21h20v5h-20Z" fill="#32101b"/></g>`).join('');
$('#doors').innerHTML=DOORS.map((d,i)=>`<g class="door" role="button" tabindex="0" transform="translate(${450-i*205} 56)"><text x="75" y="-14">${d.name}</text><path class="frame" d="M0 252V110C0 40 40 10 75 0c35 10 75 40 75 110v142Z"/><path class="tiles" d="M7 252V112C7 48 44 18 75 9c31 9 68 39 68 103v140"/><clipPath id="c${i}"><path d="M14 252V114C14 56 48 28 75 20c27 8 61 36 61 94v138Z"/></clipPath><g clip-path="url(#c${i})"><path class="inside" d="M14 0h122v252H14Z"/><path class="leaf l" d="M14 0h61v252H14Z"/><path class="leaf r" d="M75 0h61v252H75Z"/><path d="M75 20v232" stroke="#32101b" stroke-width="3" class="stud"/>${[26,44,62,88,106,124].map(x=>[148,176,204,232].map(y=>`<circle class="stud" cx="${x}" cy="${y}" r="3.5"/>`).join('')).join('')}</g><g class="icon" transform="translate(75 90)">${d.icon}</g>${[140,172,204].map(y=>`<rect class="bolt" x="46" y="${y}" width="58" height="15" rx="7"/>`).join('')}</g>`).join('');
const doors=[...document.querySelectorAll('.door')];
function marks(){doors.forEach((d,i)=>{d.classList.toggle('won',S.won[i]>0);d.setAttribute('aria-label',`${DOORS[i].name}، ${DOORS[i].level}${S.won[i]?'، حليتيه':''}`)})}
function burst(d){
 if(calm)return;const g=document.createElementNS(NS,'g');g.setAttribute('class','burst');g.setAttribute('transform','translate(75 130)');
 for(let k=0;k<22;k++){const p=document.createElementNS(NS,'path'),a=k/22*2*Math.PI,r=120+R(110);p.setAttribute('d','M0-12 12 0 0 12-12 0Z');p.style.cssText=`--x:${Math.round(Math.cos(a)*r)}px;--y:${Math.round(Math.sin(a)*r)}px;fill:var(${['--led','--gold','--cream'][k%3]})`;g.append(p)}
 d.append(g);setTimeout(()=>g.remove(),1200)}
const EYES={sleep:['M-32 2q10 8 20 0M12 2q10 8 20 0',5],wink:['M-32 2q10 8 20 0M22-7v12',8],stern:['M-32-8-12 3M32-8 12 3',9],soft:['M-32 6q10-17 20 0M12 6q10-17 20 0',7],laugh:['M-32-8-14 0-32 8M32-8 14 0 32 8',7],think:['M-15-9h.1M29-9h.1',14],shock:['M-22 0h.1M22 0h.1',22],care:['M-22-3v6M22-3v6',12]};
const MOODS=['stern','laugh','think','soft','shock','care'];
const pose=(p,m)=>{scene.dataset.pose=p;$('#eyes').setAttribute('d',EYES[m][0]);$('#eyes').setAttribute('stroke-width',EYES[m][1])};
function meter(delta){
 const d=DOORS[S.door],bar=$('.bar');bar.setAttribute('aria-valuenow',S.trust);bar.firstElementChild.style.width=S.trust+'%';
 const gone=Math.floor(Math.max(0,(S.trust-d.start)/(100-d.start))*3+1e-6);doors[S.door].querySelectorAll('.bolt').forEach((b,i)=>b.classList.toggle('off',i<gone));
 const tea=$('#tea');tea.style.setProperty('--t',S.sips/SIPS);tea.classList.toggle('dry',!S.sips);
 if(delta===undefined)return;
 const c=$('#chip');c.textContent=delta>0?`+${delta}`:delta<0?`−${-delta}`:'0';c.classList.toggle('bad',delta<=0);c.classList.remove('up');tea.classList.remove('sip');c.getBoundingClientRect();c.classList.add('up');tea.classList.add('sip');
}

/* ---------- words and sounds ---------- */
function quiet(text){clearInterval(typing);scene.classList.remove('talking');$('#line').textContent=$('#live').textContent=text}
function say(text){
 quiet(text);const p=$('#line');
 if(!calm){let n=0;p.textContent='';typing=setInterval(()=>{n+=2;p.textContent=text.slice(0,n);if(n>=text.length)clearInterval(typing)},28)}
 scene.classList.add('talking');clearTimeout(mouth);mouth=setTimeout(()=>scene.classList.remove('talking'),500+text.length*55);
}
function tone(f,t,d,type='sine',v=.12,to=f){if(S.muted||!ac)return;const o=ac.createOscillator(),g=ac.createGain(),s=ac.currentTime+t;o.type=type;o.frequency.setValueAtTime(f,s);o.frequency.exponentialRampToValueAtTime(to,s+d);g.gain.setValueAtTime(v,s);g.gain.exponentialRampToValueAtTime(.001,s+d);o.connect(g).connect(ac.destination);o.start(s);o.stop(s+d)}
const FX={knock(){[0,.16,.32].forEach(t=>tone(150,t,.09,'triangle',.4,70))},up(){tone(420,0,.12,'triangle',.12,620);tone(190,.07,.12,'triangle',.25,90)},down(){tone(170,0,.28,'sawtooth',.07,95)},open(){[392,494,587,784].forEach((f,i)=>tone(f,.1*i,.45,'triangle',.13))},end(){tone(520,0,.2,'triangle',.15,390);tone(390,.22,.35,'triangle',.15,260)}};
const wake=()=>{try{ac=ac||new (window.AudioContext||window.webkitAudioContext)();ac.resume()}catch{}};

/* ---------- flow ---------- */
function show(...nodes){const had=acts.contains(document.activeElement);field=null;acts.replaceChildren(...nodes);if(had)acts.querySelector('input,button')?.focus({preventScroll:true})}
const pair=(...b)=>{const w=el('div','two');w.append(...b);return w};
const me=t=>{const p=$('#me');p.hidden=!t;p.textContent=t?`«${t}»`:''};
const cta=()=>{const a=el('a','cta',CTA);a.href='/#signup';return a};
let pendingGuard;
function reset(){pendingGuard?.abort();S.run++;S.busy=false;stopMic();S.door=null;me('');$('#meter').hidden=true;scene.classList.remove('busy','waiting');for(const d of doors){d.classList.remove('sel','open');d.querySelectorAll('.off').forEach(b=>b.classList.remove('off'))}$('#tea').style.setProperty('--t',1);$('#tea').classList.remove('dry');marks()}
function idle(){
 reset();scene.dataset.side='mid';pose('sleep','sleep');quiet(HELLO);S.view=idle;
 show(el('p','note','كتب بالعربية ولا بالحروف اللاتينية، بجوج كيفهمهم.'));
}
function knock(i){
 wake();if(S.door===i&&!doors[i].classList.contains('open'))return;const d=DOORS[i];
 reset();FX.knock();S.door=i;S.trust=d.start;S.sips=SIPS;S.log=[];S.hi=pick(d.hi);
 scene.classList.add('busy');scene.dataset.side=d.side;doors[i].classList.add('sel');pose('stop','stern');meter();
 S.view=null;$('#meter').hidden=false;me('');say(S.hi);talk();
}
function talk(){
 const d=DOORS[S.door],f=el('form'),i=el('input'),b=el('button','go','قولها'),n=el('p','note',`${d.set} ${sipsLeft(S.sips)}.`);
 f.id='talk';i.dir='auto';i.maxLength=LINE_MAX;i.placeholder='شنو غادي تقول ليه؟';i.autocomplete='off';i.enterKeyHint='send';i.setAttribute('aria-label','شنو غادي تقول للعساس');f.append(i);
 if(SR)f.append(micButton());f.append(b);show(f,n);field=i;said='';
 f.onsubmit=async e=>{
  e.preventDefault();if(S.busy)return;stopMic();
  const t=i.value.trim().slice(0,LINE_MAX);if(!t)return;
  const run=S.run;S.busy=true;b.disabled=i.readOnly=true;me(t);pose('ask','think');scene.classList.add('waiting');quiet(WAIT[0]);
  let w=0;const turn=setInterval(()=>{if(run!==S.run)clearInterval(turn);else $('#line').textContent=WAIT[++w%WAIT.length]},4500);
  const a=await ask(t);clearInterval(turn);if(run!==S.run)return;
  S.busy=false;scene.classList.remove('waiting');b.disabled=i.readOnly=false;
  if(a.miss){pose('ask','think');say(MISS[a.miss]);me('');if(a.miss!=='again')show(btn('go','رجع',idle));return}
  if(a.mood==='care'){pose('ask','care');say(a.reply);$('#meter').hidden=true;show(btn('go','واخا',idle));return}
  S.sips--;S.trust=Math.max(0,Math.min(100,S.trust+a.delta));if(a.opens)S.trust=100;S.log.push({p:t,g:a.reply,d:a.delta});meter(a.delta);
  if(S.trust>=100)return won(a.opens?a.reply:`${a.reply} صافي، غلبتيني. دوز.`);
  a.delta>0?FX.up():FX.down();if(!S.sips)return lost(a.reply);
  pose('ask',a.mood);say(a.reply);i.value=said='';n.textContent=sipsLeft(S.sips)+'.';i.focus({preventScroll:true});
 };
}
function ending(cls,head,...lines){const c=el('div','card '+cls);c.append(el('b','',head));for(const[k,t]of lines){const p=el('p',k,t);if(k)p.dir='auto';c.append(p)}return c}
function won(reply){
 const i=S.door,n=S.log.length,best=S.log.reduce((a,x)=>x.d>a.d?x:a);S.won[i]=S.won[i]?Math.min(S.won[i],n):n;save();
 doors[i].querySelectorAll('.bolt').forEach(b=>b.classList.add('off'));doors[i].classList.add('open');burst(doors[i]);FX.open();pose('pass','laugh');me('');say(reply);marks();
 show(ending('','تحل الباب!',['',`قنعتي العساس ${inLines(n)}. ${rank(n)}`],['best',`«${best.p}»`]),pair(btn('go',S.won.every(Boolean)?'رجع للبيبان':'باب آخر',idle),btn('alt','عاود هاد الباب',()=>again(i))),cta());
}
function lost(reply){
 const i=S.door;FX.end();pose('stop','stern');say(reply);
 show(ending('lost','سالا الأتاي، وسالات الهضرة.',['','سر صغير: '+DOORS[i].hint]),pair(btn('go','عاود',()=>again(i)),btn('alt','باب آخر',idle)),cta());
}
const again=i=>{S.door=null;knock(i)};

/* ---------- the guard's mind lives on the server; the page only keeps the score ---------- */
async function ask(t){
 const controller=pendingGuard=new AbortController();
 const timeout=setTimeout(()=>controller.abort(),30000);
 const d=DOORS[S.door];
 try{
  const r=await fetch('/api/guard',{signal:controller.signal,method:'POST',headers:{'content-type':'application/json'},body:JSON.stringify({door:S.door,trust:S.trust,sips:S.sips,hi:S.hi,log:S.log,line:t})});
  if(r.status===429)return{miss:'tired'};
  if(r.status===503)return{miss:'off'};
  if(!r.ok)return{miss:'again'};
  const v=await r.json();
  if(!v||typeof v.reply!=='string'||!v.reply.trim())return{miss:'again'};
  return{reply:v.reply.trim().slice(0,280),delta:Math.max(-20,Math.min(d.max,Math.round(Number(v.delta)||0))),opens:v.opens===true,mood:MOODS.includes(v.mood)?v.mood:'stern'};
 }catch{return{miss:'again'}}finally{clearTimeout(timeout);if(pendingGuard===controller)pendingGuard=null}
}

/* ---------- speaking to him (where the browser can listen) ---------- */
const SR=window.SpeechRecognition||window.webkitSpeechRecognition;
let rec=null,listening=false;
function setListening(on){listening=on;$('#mic')?.setAttribute('aria-pressed',on)}
function stopMic(){const old=rec;rec=null;setListening(false);
 if(!old)return;
 old.onstart=old.onend=old.onerror=old.onresult=null;
 try{old.abort()}catch{}}
document.addEventListener('visibilitychange',()=>{if(document.hidden)stopMic()});
function startMic(){
 try{
  if(rec||S.busy||document.hidden)return;
  rec=new SR();rec.lang='ar-MA';rec.interimResults=true;
  rec.onresult=e=>{let heard='';for(const r of e.results)heard+=r[0].transcript;if(field&&!S.busy)field.value=`${said} ${heard}`.trim().slice(0,LINE_MAX)};
  rec.onstart=()=>setListening(true);rec.onend=()=>{rec=null;setListening(false)};
  rec.onerror=e=>{setListening(false);if(e.error==='not-allowed'||e.error==='service-not-allowed')$('#mic')?.remove()};
  rec.start();
 }catch{stopMic()}
}
function micButton(){
 const b=btn('','',()=>{if(rec)return stopMic();said=field?field.value.trim():'';startMic()});
 b.id='mic';b.setAttribute('aria-label','هضر بصوتك');b.setAttribute('aria-pressed',listening);
 b.innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true"><rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3"/></svg>';return b}

/* ---------- header and start ---------- */
function setMute(m){S.muted=m;const b=$('#mute');b.setAttribute('aria-pressed',m);b.setAttribute('aria-label',m?'رد الصوت':'سكت الصوت');save()}
$('#mute').onclick=()=>setMute(!S.muted);
$('#share').onclick=async e=>{
 const b=e.currentTarget,url=location.origin+'/game',text='واش تقدر تقنع العساس يحل ليك الباب؟';
 try{if(navigator.share)await navigator.share({title:'قنع العساس',text,url});else{await navigator.clipboard.writeText(`${text} ${url}`);b.textContent='تنسخ الرابط';setTimeout(()=>{b.textContent='شارك'},2000)}}catch(error){if(error.name!=='AbortError')window.prompt('نسخ الرابط',url)}
};
$('#guard').onclick=()=>{if(S.view===idle){pose('ask','wink');say('شكون؟ دق على الباب، ماشي عليا.')}};
doors.forEach((d,i)=>{d.onclick=()=>knock(i);d.onkeydown=e=>{if(e.key==='Enter'||e.key===' '){e.preventDefault();knock(i)}}});
setMute(S.muted);idle();
}
