const IFT_STAMP='IFTAR_BUILD:20261228075752:';
const IFT_AFTER=600000,IFT_FLOOR=Date.UTC(2026,11,1);
let IFT='',IFT_OF='',IFT_EL=null,IFT_T=0,IFT_SAID='',IFT_KEY='',IFT_CARD=false;
function iftarPhase(now,fajr,maghrib,month,lead,suhoor){
if(month!==9||now<IFT_FLOOR||!(fajr>0)||!(maghrib>fajr))return'';
if(suhoor>0&&now>=fajr - suhoor*60000&&now<fajr)return'suhoor';
if(!(lead>0)||now<maghrib - lead*60000||now>=maghrib + IFT_AFTER)return'';
return now>=maghrib?'after':iftarLeft(now,maghrib)<60?'last':'iftar';
}
const iftarLeft=(now,to)=>Math.max(0,Math.ceil((to - now)/ 1000));
const iftarDigits=(left,last)=>last?String(left):pad(Math.floor(left / 60))+':'+ pad(left%60);
function iftarDay(now){
const p=riyadhParts(new Date(now)),midnight=now - now%1000 -(p.h*3600 + p.mi*60 + p.s)*1000;
const[f,m,i]=['Fajr','Maghrib','Isha'].map(k=>PRAYERS.find(q=>q.key===k));
if(!f||!m||!i)return null;
return{f,m,i,date:p.y +'-'+ pad(p.mo)+'-'+ pad(p.d),fajr:midnight +(f.h*60 + f.mi)*60000,maghrib:midnight +(m.h*60 + m.mi)*60000,
lead:adhanHidden(ADHAN_BIT.Maghrib)?0:CONFIG.iftar,suhoor:adhanHidden(ADHAN_BIT.Fajr)?0:CONFIG.suhoor};
}
function iftarKhatma(){try{const n=+window.UrtvNative.khatmaNext();return n>0&&n<31?n:0;}catch(e){return 0;}}
function iftarDawn(d){
const[y,mo,da]=d.date.split('-').map(Number),x=new Date(Date.UTC(y,mo - 1,da + 1)),at=q=>{const[h,m]=String(computePrayers(q).Fajr).split(':').map(Number);return h*60 + m;};
const m=(d.f.h*60 + d.f.mi +(at({y:x.getUTCFullYear(),mo:x.getUTCMonth()+ 1,d:x.getUTCDate()})- at({y,mo,d:da})+ 2160)%1440 - 720 + 1440)%1440;
return m>=0?{h:Math.floor(m / 60),mi:m%60}:d.f;
}
function iftarWords(ph,d,h){
const T=x=>fmtTime(x.h,x.mi),tomorrow=hijriToday(1).m;
const k=iftarKhatma(),wird=[k?'Family Khatma':'Daily Quran','Juz '+ ar(k||Math.max(1,Math.min(30,h.d)))];
if(ph==='suhoor'){
const m=d.m.h*60 + d.m.mi - d.f.h*60 - d.f.mi;
return{l:'Time left to imsak',a:'Fajr adhan '+ T(d.f),b:[['Iftar',T(d.m)],['Fasting hours',ar(Math.floor(m / 60)+':'+ pad(m%60))+' hours'],wird]};
}
const tw=CONFIG.taraweeh.split(':'),dawn=iftarDawn(d);
return{l:'Time left to iftar',a:'Maghrib adhan '+ T(d.m),b:tomorrow!==9?[['Isha',T(d.i)],['Fajr',T(dawn)],wird]
:[['Taraweeh',CONFIG.taraweeh?fmtTime(+tw[0],+tw[1]):'After Isha '+ T(d.i)],['Imsak',T(dawn)],wird]};
}
function iftarDraw(){
clearTimeout(IFT_T);
if(CONFIG.widget||!(CONFIG.iftar||CONFIG.suhoor)||!PRAYERS.length)return;
const now=Date.now(),d=iftarDay(now);
let ph='',h=null;
if(d){
ph=iftarPhase(now,d.fajr,d.maghrib,9,d.lead,d.suhoor);
if(ph){h=hijriToday();if(h.m!==9||clockOff())ph='';}
if(!ph)for(const s of[d.lead&&d.maghrib - d.lead*60000,d.suhoor&&d.fajr - d.suhoor*60000])if(s>now&&s - now<16000)IFT_T=setTimeout(iftarDraw,s - now + 20);
}
IFT_KEY=ph?d.date +(ph==='suhoor'?'s':''):'';
if(ph&&(IFT_KEY===IFTAR_SHUT||IFT_KEY===iftarKept()))ph='';
if(!ph){iftarHide();return;}
const of=[ph,d.fajr,d.maghrib,d.i.h*60 + d.i.mi].join();
if(of!==IFT_OF){
IFT_OF=of;
iftarBuild();
const w=iftarWords(ph,d,h),q=c=>IFT_EL.querySelector(c),wx=document.getElementById('wx-temp');
IFT_EL.className='ift '+ ph +(LATIN?' lt':'');
setText(q('.ift-d'),ar(h.d)+' Ramadan '+ ar(h.y));
setText(q('.ift-c'),CONFIG.city +(wx&&wx.textContent?SEP + wx.textContent:''));
setText(q('.ift-l'),w.l);setText(q('.ift-a'),w.a);
IFT_EL.querySelectorAll('.ift-bx div').forEach((b,k)=>{setText(b.firstChild,w.b[k][0]);setText(b.lastChild,w.b[k][1]);});
iftarFit();
IFT=ph;
document.documentElement.classList.add('iftar');
tickAdhanBar();
eidTick();
}
const card=!!(REM_NOW||DUA_NOW);
if(!card&&IFT_CARD!=='mine'){remNative('reminderShown',true);IFT_CARD='mine';}else if(card)IFT_CARD=false;
if(ph==='after'){IFT_T=setTimeout(iftarDraw,Math.min(15000,d.maghrib + IFT_AFTER - now));return;}
const to=ph==='suhoor'?d.fajr:d.maghrib;
iftarCells(ar(iftarDigits(iftarLeft(now,to),ph==='last')));
IFT_T=setTimeout(iftarDraw,(to - now)%1000||1000);
}
function iftarBuild(){
if(IFT_EL)return;
if(!document.getElementById('ift-css')){
const st=document.createElement('style');
st.id='ift-css';
st.textContent=`
  .ift{position:fixed;top:0;right:0;bottom:0;left:0;z-index:8;overflow:hidden;background:#070B16 center/cover no-repeat;color:#FFFDF6;font-weight:400;contain:strict}
  html.iftar .adbar{z-index:9}html.iftar .rm{z-index:10}html.iftar .stage{visibility:hidden}
  .ift p,.ift b{margin:0;font-weight:500}
  .ift-sh{position:absolute;top:0;right:0;bottom:0;left:0;background:linear-gradient(rgba(4,8,20,.25),rgba(4,8,20,.1) 45%,rgba(3,5,10,.75))}
  .ift-tp{position:absolute;top:7.4vh;left:5.73vw;right:5.73vw;display:flex;justify-content:space-between;font-size:3.7vh}
  .ift-tp span,.ift-a{color:rgba(255,253,246,.72)}
  .ift-l,.ift-n,.ift-a,.ift-w{position:absolute;left:0;right:0;text-align:center;white-space:nowrap}
  .ift .ift-l{top:26.8vh;font-size:4.8vh;color:#EBC77F}
  .ift-n{top:33.4vh;height:35vh;display:flex;align-items:center;justify-content:center;direction:ltr;font:700 27.8vh/35vh 'ThmanyahDisplay','Thmanyah',serif;contain:strict}
  .ift-n i{font-style:normal;width:.53em;flex:0 0 auto;text-align:center}.ift.lt .ift-n i{width:.62em}   /* the widest figure of the two sets */
  .ift .ift-n i.c{width:.42em;font-size:.63em;color:#EBC77F;position:relative;top:-.07em}
  .ift .ift-a{top:68vh;font-size:3.9vh;font-weight:400}
  .ift .ift-w{display:none;top:0;height:100vh;line-height:100vh;font-family:'ThmanyahDisplay','Thmanyah',serif;font-weight:700;font-size:13.9vh}
  .ift-bx{position:absolute;bottom:7.2vh;left:5vw;right:5vw;display:flex}
  .ift-bx div{flex:1 1 0;min-width:0;margin:0 .73vw;box-sizing:border-box;padding:3.1vh 2vw 3.2vh;background:rgba(18,19,22,.62);border:1px solid rgba(255,255,255,.12);border-radius:2.4vh}
  .ift-bx p{font-size:2.8vh;color:#EBC77F}.ift-bx b{display:block;font-size:5vh;line-height:1.45;white-space:nowrap}
  .ift.last .ift-n{font-size:37vh}
  .ift.last .ift-bx,.ift.after .ift-bx,.ift.after .ift-l,.ift.after .ift-n,.ift.after .ift-a{display:none}
  .ift.after .ift-w{display:block}html[lang="en"] .ift .ift-w{font-size:9.6vh}`;
document.head.appendChild(st);
}
const el=document.createElement('div'),night=NIGHTS.find(x=>x.u.indexOf('uqAUg1zvMXQ')>=0);
el.className='ift';
el.innerHTML='<div class="ift-sh"></div><div class="ift-tp"><b class="ift-d"></b><span class="ift-c"></span></div><p class="ift-l"></p><div class="ift-n"></div><p class="ift-a"></p><p class="ift-w"></p><div class="ift-bx">'+'<div><p></p><b></b></div>'.repeat(3)+'</div>';
setText(el.querySelector('.ift-w'),'May Allah accept it');
if(night)el.style.backgroundImage='url("'+ night.u +'")';
document.body.appendChild(IFT_EL=el);
}
function iftarCells(s){
const n=IFT_EL.querySelector('.ift-n');
if(n.children.length!==s.length)n.innerHTML=s.replace(/./g,c=>c===':'?'<i class="c">:</i>':'<i></i>');
for(let k=0;k<s.length;k++)setText(n.children[k],s[k]);
}
function iftarFit(){
IFT_EL.querySelectorAll('.ift-bx b').forEach(b=>{b.style.fontSize='';const r=b.clientWidth /(b.scrollWidth||1);if(r>0&&r<1)b.style.fontSize=5*r*.98 +'vh';});
}
function iftarHide(){
if(!IFT)return;
IFT=IFT_OF='';IFT_CARD=false;
document.documentElement.classList.remove('iftar');
IFT_EL.remove();IFT_EL=null;
if(!REM_NOW&&!DUA_NOW)remNative('reminderShown',false);
tickAdhanBar();
eidTick();
}
function iftarKept(){try{return localStorage.getItem('iftarShut')||'';}catch(e){return'';}}
function iftarKey(k){
if(k==='back'||IFT==='after'){
IFTAR_SHUT=IFT_KEY;
try{localStorage.setItem('iftarShut',IFT_KEY);}catch(e){}
remNative('iftarClosed',IFT_KEY);
iftarDraw();
}
return k==='back';
}
IFTAR={
stamp:IFT_STAMP,
tick(){if(!IFT)iftarDraw();},
heard(){const s=ADHAN_HIDE + IFTAR_SHUT;if(IFT&&s!==IFT_SAID)iftarDraw();IFT_SAID=s;},
up:()=>!!IFT,
counts:()=>!!IFT&&IFT!=='after',
key:iftarKey,
};
