const EID_STAMP='EID_BUILD:20261231004312:';
const EID_ON=_Q.get('eid')==='1',EID_OFF=_Q.get('eidoff')||'';
(()=>{
const st=document.createElement('style');
st.textContent=`
    .eid{position:fixed;top:0;right:0;bottom:0;left:0;z-index:8;background:var(--eg);color:var(--ew);opacity:0;transition:opacity .8s ease}
    .eid.on{opacity:1}
    html.lowram .eid{transition:none}
    html.eidup body>*{visibility:hidden!important}
    html.eidup body>.eid,html.eidup body>.adbar,html.eidup body>.rm,html.eidup body>.dimmer,html.eidup body>#spkick{visibility:visible!important}
    html.eidup .adbar,html.eidup .rm{z-index:9}
    .eid-band{position:absolute;top:0;left:0;right:0;height:58.9vh;display:flex;direction:ltr;background:var(--eg)}
    .eid-band i{display:block;flex:1 1 0;height:100%;background:50% 35%/cover no-repeat}
    .eid-band i + i{margin-left:.55vh}
    .eid-ground{position:absolute;top:58.5vh;left:0;right:0;bottom:0;background:var(--eg)}
    .eid svg{position:absolute;left:0;top:52.2vh;width:100%;height:6.4vh;display:block}
    .eid-in{position:absolute;top:0;right:0;bottom:0;left:0}
    .eid-say,.eid-now{position:absolute;white-space:nowrap}
    .eid-say{top:61.6vh;right:10.2vh;text-align:right;max-width:112vh}
    .eid-now{bottom:7.2vh;left:10.2vh;text-align:left}
    .eid-over{font-size:3.9vh;font-weight:500;line-height:1.5;color:var(--ek)}
    .eid-title{font-family:'ThmanyahDisplay','Thmanyah',sans-serif;font-weight:700;font-size:18.1vh;line-height:1.26}
    html[lang=en] .eid-title{font-size:12.8vh;line-height:1.5}
    .eid-under,.eid-date,.eid-next{font-size:3.35vh;line-height:1.5;color:var(--es)}
    .eid-under,.eid-over{overflow:hidden;text-overflow:ellipsis}
    .eid-clock{font-family:'ThmanyahDisplay','Thmanyah',sans-serif;font-weight:700;font-size:13.9vh;line-height:1.2}
    .eid-clock small{font-family:'Thmanyah',sans-serif;font-weight:400;font-size:3.7vh;margin-right:1.6vh;color:var(--es)}
    .eid-next b{font-weight:500;color:var(--ek)}
    .eid-next .pt{display:inline-block;margin-right:.35em}
    html[lang=en] .eid-say{right:auto;left:10.2vh;text-align:left}
    html[lang=en] .eid-now{left:auto;right:10.2vh;text-align:right}
    html[lang=en] .eid-clock small{margin-right:0;margin-left:1.6vh}
    html .eid-clock small:empty{margin:0}
    html[lang=en] .eid-next .pt{margin-right:0;margin-left:.35em}
    .tk .eid-band{height:44vh}
    .tk .eid-ground{top:43.5vh}
    .tk svg{top:37.2vh}
    .tk-say{position:absolute;top:46.3vh;left:0;right:0;text-align:center;white-space:nowrap}
    .tk-foot{position:absolute;bottom:5.9vh;left:10.2vh;right:10.2vh;display:flex;justify-content:space-between;align-items:baseline;font-size:3.35vh;color:var(--es)}
    .tk-words{font-family:'ThmanyahDisplay','Thmanyah',sans-serif;font-weight:700;white-space:pre}
    .tk-say .tk-words{font-size:11.1vh;line-height:1.36;margin-top:2vh}
    .tk-now{direction:ltr;display:flex;align-items:baseline}
    .tk-now b{font-family:'ThmanyahDisplay','Thmanyah',sans-serif;font-weight:700;font-size:7.8vh;line-height:1;color:var(--ew);margin-right:1.3vh}
    .rm.tk-card{border:0;background:rgb(30,33,39);color:#FFFDF6;border-radius:3.7vh;padding:3.5vh 5.2vh;gap:4.6vh}
    .tk-card>div{flex:1}
    .tk-card .tk-words{display:inline-block;text-align:right;font-size:5.9vh;line-height:1.45;margin-top:1.3vh}
    .tk-name{font-size:3.15vh;color:#EBC77F}
    .tk-card button{flex:0 0 auto;width:27.8vh;padding:3.7vh 0;border:0;border-radius:2.4vh;background:#FFFDF6;color:#17150F;font:inherit;font-weight:500;font-size:4.1vh}`;
document.head.appendChild(st);
})();
function eidAt(n,min,maghrib,on=EID_ON,off=EID_OFF,shift=CONFIG.hijri,said=EID_SAID){
if(!on)return null;
const h=houseHijri(n,shift,said),eve=maghrib>=0&&min>=maghrib;
const r=h.m===10&&h.d<=3?{eid:10,n:h.d}:h.m===12&&h.d>=10&&h.d<=13?{eid:12,n:h.d - 9}
:eve&&h.m===12&&h.d===9?{eid:12,n:0}:eve&&h.m===9&&(h.d>=30||h.d===29&&said===n + 1)?{eid:10,n:0}:null;
if(!r||h.y +'-'+ r.eid===off)return null;
r.y=h.y;r.first=n - r.n + 1;
return r;
}
function eidStrip(shapes,band){
const fit=x=>Math.max(.5,Math.min(2.2,x));
let sum=0,k=0;
while(k<shapes.length&&k<5&&sum<band*.85)sum +=fit(shapes[k++]);
const fill=sum<band*.85,all=fill?band:sum,w=shapes.slice(0,k).map(x=>fit(x)/ all);
return{own:k,w:fill?w.concat(1 - sum / all):w};
}
const EID_DAYS={10:['First day of Eid al-Fitr','Second day of Eid al-Fitr','Third day of Eid al-Fitr'],12:['First day of Eid al-Adha','First day of Tashreeq','Second day of Tashreeq','Third day of Tashreeq']};
const EID_LOOK={
10:[['#FBF7EC','#17150F','#8A5A12','#5B5545'],['#0E1220','#FFFDF6','#EBC77F','rgba(255,253,246,.72)']],
12:[['#F6EBDD','#1B120D','#9B3A22','#5F4B3E'],['#17100D','#FFFDF6','#E9A566','rgba(255,253,246,.72)']]};
const EID_PHOTOS={10:['yUcH008GS6A','f5ZB0LHwi0s','LAj90eAXOZA','XDtzu1D2P8c'],12:['0rvKw0fDiHk','XDtzu1D2P8c','t3dlLOhdEzs','LAj90eAXOZA','f5ZB0LHwi0s'],evening:'9hWJs7iblh8'},
EID_LOW={yUcH008GS6A:60,'0rvKw0fDiHk':60,f5ZB0LHwi0s:8,XDtzu1D2P8c:55,t3dlLOhdEzs:92};
const EID_SHOW=20,EID_ROUND=30;
let EID_UP=false,EID_TURN=0;
function eidEdge(e,dark){
let s='';
const dia=(x,y,r,c)=>`<path fill="${c}" d="M${x} ${y - r}l${r} ${r}l${-r} ${r}l${-r} ${-r}z"/>`,box=(y,h,c)=>`<rect y="${y}" width="1920" height="${h}" fill="${c}"/>`;
if(e===10){
const g=EID_LOOK[10][dark?1:0][0],dot=dark?'#EBC77F':'#C98A2B';
for(let x=0;x<=1920;x +=96)s +=`<path fill="${g}" d="M${x - 48} 70v-22h12v-16h12v-16h12v-16h24v16h12v16h12v16h12v22z"/>`+ dia(x,47,9,dot);
}else{
const[cloth,deep,light,bright]=dark?['#5E1F17','#17100D','#F6EBDD','#C8642F']:['#8E2F23','#1B120D','#F6EBDD','#D9822B'];
s=box(0,70,cloth)+ box(0,5,deep)+ box(8,3,light)+ box(57,3,light)+ box(63,7,deep);
for(let i=0;i<40;i++)s +=`<path fill="${i%2?deep:bright}" d="M${i*48} 54l24 -38l24 38z"/>`+ dia(i*48 + 24,43,6,light)+ dia(i*48 + 48,23,5,light);
}
return`<svg viewBox="0 0 1920 69" preserveAspectRatio="none" aria-hidden="true">${s}</svg>`;
}
function eidTomorrow(){
try{
const p=riyadhParts(),x=new Date(Date.UTC(p.y,p.mo - 1,p.d + 1)),min=(t,k)=>{const[h,m]=String(t[k]).split(':').map(Number);return h*60 + m;};
const a=computePrayers({y:p.y,mo:p.mo,d:p.d}),b=computePrayers({y:x.getUTCFullYear(),mo:x.getUTCMonth()+ 1,d:x.getUTCDate()});
return['Fajr','Sunrise'].map(k=>{const v=min(DAY_TIMES,k)+ min(b,k)- min(a,k);return isNaN(v)?'':SD_NAMES[k]+' '+ fmtTime(Math.floor(v / 60),v%60);}).filter(Boolean).join(SEP);
}catch(e){return'';}
}
function eidBand(el,e,dark){
const id=e.n&&dark?EID_PHOTOS.evening:EID_PHOTOS[e.eid][e.n],ours=BGS.concat(NIGHTS).find(b=>b.u.includes(id +'.')),now=ours?`url('${ours.u}')`:(document.querySelector('.photo')||{style:{}}).style.backgroundImage||'',put=(urls,w)=>{el.innerHTML='';urls.forEach((u,i)=>{const d=document.createElement('i');d.style.flexGrow=w[i];d.style.backgroundImage=u;if(u===now)d.style.backgroundPosition='50% '+(EID_LOW[id]||50)+'%';el.appendChild(d);});};
if(!el.children.length)put([now],[1]);
const own=ownPhotos().filter((x,k)=>!NIGHT_ON||CONFIG.ownDark.includes(k + 1));
if(el.__turn===EID_TURN + id)return;
el.__turn=EID_TURN + id;
if(!own.length){put([now],[1]);return;}
const band=innerWidth /(innerHeight*.589),got=[],most=Math.min(own.length,CONFIG.lowram?3:5);
const next=i=>{
if(!document.contains(el)||el.__turn!==EID_TURN + id)return;
if(i<most&&eidStrip(got.map(g=>g[1]),band).w.length>got.length){
const im=new Image(),u=own[(EID_TURN*3 + i)%own.length].url;
im.onload=()=>{got.push([u,im.naturalWidth / im.naturalHeight]);next(i + 1);};
im.onerror=()=>next(i + 1);
im.src=u;
return;
}
if(!got.length)return;
const s=eidStrip(got.map(g=>g[1]),band),urls=got.slice(0,s.own).map(g=>`url('${g[0]}')`);
if(s.w.length>s.own)urls.push(now);
put(urls,s.w);
};
next(0);
}
function eidDate(n,h){
const[y,mo,d]=dayOf(n);
return gregFmt({timeZone:'UTC',weekday:'long',day:'numeric',month:'long'}).format(new Date(Date.UTC(y,mo - 1,d,12))).replace(',','')
+(CONFIG.noHijri?'':SEP + ar(h.d)+' '+(typeof HIJRI_EN!=='undefined'?HIJRI_EN:HIJRI_MONTHS)[h.m - 1]);
}
function eidDraw(p,n){
const min=p.h*60 + p.mi,set=sdMins('Maghrib'),rise=sdMins('Sunrise');
const e=!(IFTAR&&IFTAR.up())&&!(MORNING&&MORNING.up())&&CONFIG.occasion&&!_Q.get('clean')&&!clockOff()&&min%EID_ROUND<EID_SHOW?eidAt(n,min,set==null?-1:set):null;
let el=document.querySelector('body > .eid:not(.tk)');
if(!e){
if(!EID_UP)return;
EID_UP=false;
document.documentElement.classList.remove('eidup');
if(el){el.classList.remove('on');setTimeout(()=>el.remove(),CONFIG.lowram?0:900);}
return;
}
const dark=!e.n||min<(rise==null?360:rise)||min>=(set==null?1080:set),key=e.eid +(dark?'d':'l');
if(!EID_UP||!el){
if(el)el.remove();
el=document.createElement('div');
el.className='eid';
el.innerHTML='<div class="eid-band"></div><div class="eid-ground"></div><div class="eid-in"><div class="eid-say"><div class="eid-over"></div><div class="eid-title"></div><div class="eid-under"></div></div>'
+'<div class="eid-now"><div class="eid-date"></div><div class="eid-clock"><span></span><small></small></div><div class="eid-next"></div></div></div>';
document.body.appendChild(el);
EID_UP=true;EID_TURN++;
void el.offsetWidth;
el.classList.add('on');
setTimeout(()=>{if(EID_UP)document.documentElement.classList.add('eidup');},CONFIG.lowram?0:850);
}
const q=c=>el.querySelector('.eid-'+ c);
if(el.__key!==key){
el.__key=key;
['--eg','--ew','--ek','--es'].forEach((v,i)=>el.style.setProperty(v,EID_LOOK[e.eid][dark?1:0][i]));
const old=el.querySelector('svg');
if(old)old.remove();
q('ground').insertAdjacentHTML('afterend',eidEdge(e.eid,dark));
}
eidBand(q('band'),e,dark);
q('in').style.transform=(document.querySelector('.stage')||{style:{}}).style.transform||'';
let who='';
try{who=window.UrtvNative&&window.UrtvNative.eidName?String(window.UrtvNative.eidName()||'').trim():'';}catch(x){}
const wish='May you be well every year'+(who?SEP +'\u2068'+ who +'\u2069':'');
setText(q('over'),e.n?EID_DAYS[e.eid][e.n - 1]+(e.n===1&&rise!=null&&min<rise?SEP +'Sunrise'+' '+ fmtTime(Math.floor(rise / 60),rise%60):'')
:(e.eid===10?'Eid al-Fitr':'Eid al-Adha')+ SEP + eidDate(n + 1,{m:e.eid,d:e.eid===10?1:10}));
setText(q('title'),e.n?'Eid Mubarak':'Eid is tomorrow');
setText(q('under'),e.n?wish:eidTomorrow()||wish);
const t=timeParts(p.h,p.mi),np=document.getElementById('np');
setText(q('date'),eidDate(n,houseHijri(n)));
setText(q('clock').firstChild,t.t);
setText(q('clock').lastChild,t.u);
setHTML(q('next'),np&&!np.hidden?'<b>'+ esc(sdText('np-t'))+'</b>':!e.n&&min>=sdMins('Isha')?'':sdNext());
}
const TAKBEER="الله أكبر الله أكبر لا إله إلا الله،\nالله أكبر الله أكبر ولله الحمد",TK_STAY=5,TK_TURN=5,TK_PRAYERS=['Fajr','Dhuhr','Asr','Maghrib','Isha'];
let TK_NOW='',TK_UP=false;
function tkCounts(m,d,eve,i){
if(m===12)return i===5?d>=10&&d<=13:d>=9&&(d<=12||d===13&&i<=2);
return m===10?d===1&&(i===0||i===5):m===9&&eve&&(i===3||i===4);
}
const tkAt=(i,times,friday)=>i===5?times[times.length>5?5:4]- 1440 + CONFIG.iqama.Isha + 10:times[i]+(i===1&&friday?40:CONFIG.iqama[TK_PRAYERS[i]]+ 10);
const tkDue=(h,eve,min,times,friday,from=0,stay=TK_STAY)=>[0,1,2,3,4,5].findIndex(i=>tkCounts(h.m,h.d,eve,i)&&min>=tkAt(i,times,friday)+ from&&min<tkAt(i,times,friday)+ from + stay);
function tkTurn(h,eve,min,times,rise,friday){
const at=min%EID_ROUND - EID_SHOW;
if(at<0||at>=TK_TURN)return'';
if(eve)return min>=times[3]?'Eid eve, the time of the takbir':'';
if(h.m===10)return h.d!==1||min>=rise + 20?'':min<times[0]?'Eid eve, the time of the takbir':'Eid morning, the time of the takbir';
const i=tkDue(h,eve,min - at,times,friday,TK_STAY,EID_ROUND);
return i<0?'':h.d===9&&i<3?'The day of Arafah, after the prayer':h.d===9||h.d===10&&i===5?'Eid eve, after the prayer':h.d===10?'The day of Eid, after the prayer':'The days of Tashreeq, after the prayer';
}
function tkHide(){
if(!TK_NOW)return;
TK_NOW='';
document.querySelector('.tk-card').hidden=true;
remNative('reminderShown',false);
if(MORNING)MORNING.back();
}
function tkAway(){
try{localStorage.setItem('tkShut',TK_NOW);}catch(e){}
tkHide();
return true;
}
let TK_LAST={};
function tkLast(n){
const y=new Date((n - 1)*86400000),key=n +'|'+ CONFIG.prayerAdj;
if(TK_LAST.key!==key){
const[h,mi]=adjustedTimes(computePrayers({y:y.getUTCFullYear(),mo:y.getUTCMonth()+ 1,d:y.getUTCDate()})).Isha.split(':').map(Number);
TK_LAST={key,at:h*60 + mi};
}
return TK_LAST.at;
}
function tkDraw(p,n){
const h=houseHijri(n),min=p.h*60 + p.mi,times=TK_PRAYERS.map(k=>{const x=PRAYERS.find(q=>q.key===k);return x?x.h*60 + x.mi:NaN;}),rise=sdMins('Sunrise');
if(CONFIG.takbeer)times.push(tkLast(n));
const may=CONFIG.takbeer&&!CONFIG.widget&&!ADHAN_LIVE&&!(IFTAR&&IFTAR.up())&&!clockOff(),e=may?eidAt(n,1439,0,true,''):null,eve=!!e&&e.eid===10&&!e.n;
const line=may&&!_Q.get('clean')?tkTurn(h,eve,min,times,rise==null?360:rise,isFriday()):'';
tkPage(line,h.m===12,p);
const i=!may||line||REM_NOW||DUA_NOW?-1:tkDue(h,eve,min,times,isFriday()),k=i<0?'':TK_PRAYERS[Math.min(i,4)],id=i<0?'':(i===5?n - 1:n)+'-'+ k;
let shut='';try{shut=localStorage.getItem('tkShut');}catch(x){}
if(i<0||id===shut||adhanHidden(ADHAN_BIT[k])){tkHide();return;}
if(TK_NOW)return;
TK_NOW=id;
let el=document.querySelector('.tk-card');
if(!el){
el=document.createElement('div');
el.className='rm tk-card';
el.setAttribute('role','alertdialog');
el.innerHTML='<div><div class="tk-name"></div><div class="tk-words" lang="ar" dir="rtl"></div></div><button type="button"></button>';
setText(el.querySelector('.tk-name'),'Eid takbir');
setText(el.querySelector('.tk-words'),TAKBEER);
setText(el.querySelector('button'),'Done');
el.querySelector('button').onclick=tkAway;
document.body.appendChild(el);
}
el.hidden=false;
remNative('reminderShown',true);
}
function tkPage(line,adha,p){
let el=document.querySelector('.eid.tk');
if(!line){
if(!TK_UP)return;
TK_UP=false;
if(!EID_UP)document.documentElement.classList.remove('eidup');
if(el){el.classList.remove('on');setTimeout(()=>el.remove(),CONFIG.lowram?0:900);}
return;
}
if(!TK_UP||!el){
if(el)el.remove();
el=document.createElement('div');
el.className='eid tk';
el.innerHTML='<div class="eid-band"><i></i></div><div class="eid-ground"></div>'+ eidEdge(adha?12:10,true)+'<div class="eid-in"><div class="tk-say"><div class="eid-over"></div><div class="tk-words" lang="ar" dir="rtl"></div></div><div class="tk-foot"><span></span><div class="tk-now"><b></b><span></span></div></div></div>';
['--eg','--ew','--ek','--es'].forEach((v,i)=>el.style.setProperty(v,EID_LOOK[adha?12:10][1][i]));
const photo=BGS.concat(NIGHTS).find(b=>b.u.includes((adha?EID_PHOTOS.evening:EID_PHOTOS[10][0])+'.')),band=el.querySelector('i');
band.style.backgroundImage=photo?`url('${photo.u}')`:(document.querySelector('.photo')||{style:{}}).style.backgroundImage||'';
band.style.backgroundPosition=adha?'50% 66%':'50% 78%';
setText(el.querySelector('.tk-words'),TAKBEER);
document.body.appendChild(el);
TK_UP=true;
void el.offsetWidth;
el.classList.add('on');
setTimeout(()=>{if(TK_UP)document.documentElement.classList.add('eidup');},CONFIG.lowram?0:850);
}
const t=timeParts(p.h,p.mi);
setText(el.querySelector('.eid-over'),line);
setText(el.querySelector('.tk-foot').firstChild,adha?'From Fajr on Arafah day to Asr on the thirteenth':'Until the Eid prayer');
setText(el.querySelector('.tk-now b'),t.t);
setText(el.querySelector('.tk-now span'),t.u);
el.querySelector('.eid-in').style.transform=(document.querySelector('.stage')||{style:{}}).style.transform||'';
}
EID={tick:(p,n)=>{eidDraw(p,n);tkDraw(p,n);},up:()=>!!TK_NOW,hush:tkHide,away:tkAway};
