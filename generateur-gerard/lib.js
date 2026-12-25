const {createCanvas,GlobalFonts,Path2D,DOMMatrix}=require('@napi-rs/canvas');const F=__dirname+'/node_modules/@fontsource/montserrat/files/montserrat-latin-';
GlobalFonts.registerFromPath(F+'900-normal.woff2','MB');GlobalFonts.registerFromPath(F+'800-normal.woff2','MX');
const K='#1a1820',W=1080,H=1920,PI=Math.PI,TAU=PI*2,sin=Math.sin,cos=Math.cos;
const cl=(x,a=0,b=1)=>Math.max(a,Math.min(b,x)),lerp=(a,b,t)=>a+(b-a)*t,ez=t=>{t=cl(t);return t*t*(3-2*t)},back=t=>{t=cl(t);const c=1.9;return 1+(c+1)*(t-1)**3+c*(t-1)**2};
const rnd=n=>{const x=Math.sin(n*127.1+311.7)*43758.5453;return x-Math.floor(x)};
const P=f=>{const p=new Path2D();f(p);return p};
const poly=(...a)=>P(p=>{for(let i=0;i<a.length;i+=2)i?p.lineTo(a[i],a[i+1]):p.moveTo(a[0],a[1]);p.closePath()});
const rr=(x,y,w,h,r)=>P(p=>p.roundRect(x,y,w,h,r));const ell=(x,y,a,b=a,r=0)=>P(p=>p.ellipse(x,y,a,b,r,0,TAU));
function sh(c,p,fill,o={}){const lw=o.lw??11;c.lineJoin='round';c.lineCap='round';if(fill){c.fillStyle=fill;c.fill(p)}
 if(o.s!==0&&fill){c.save();c.clip(p);const q=new Path2D();q.rect(-3000,-3000,6000,6000);q.addPath(p,new DOMMatrix([1,0,0,1,-(o.s??20),-(o.s??20)*.45]));c.fillStyle='rgba(20,16,40,.17)';c.fill(q,'evenodd');c.restore()}
 if(lw){c.strokeStyle=o.st||K;c.lineWidth=lw;c.stroke(p)}}
const line=(c,p,col,w,o=11)=>{c.lineCap='round';c.lineJoin='round';if(o){c.strokeStyle=K;c.lineWidth=w+o*2;c.stroke(p)}c.strokeStyle=col;c.lineWidth=w;c.stroke(p)};
const at=(c,x,y,f,s=1,r=0,sy=s)=>{c.save();c.translate(x,y);if(r)c.rotate(r);c.scale(s,sy);f(c);c.restore()};
// ---------- textes
function txt(c,s,x,y,size,col,o={}){c.font=`${size}px ${o.f||'MB'}`;c.textAlign='center';c.textBaseline='middle';c.lineJoin='round';const w=o.w??size*.27;
 c.strokeStyle=K;c.lineWidth=w;for(const d of[0,size*.05,size*.1])c.strokeText(s,x,y+d);c.fillStyle=col;c.fillText(s,x,y)}
const COL={y:'#ffd21f',r:'#ff3b2e',g:'#3bb24a',b:'#62bff5',w:'#ffffff'};
function banner(c,s,col,t,y=300,max=940,big=170){if(t<0)return;c.font='100px MB';const size=Math.min(big,max/(c.measureText(s).width+27)*100);at(c,540,y,c=>txt(c,s,0,0,size,COL[col]||col),back(t/.22)*(1+.008*sin(t*5)),-.045)}
function subs(c,S,t){for(const[j,u]of S.u.entries())for(let i=0;i<u.w.length;i++){const w=u.w[i],n=u.w[i+1],e=n?n.s:Math.min(w.e+.25,S.u[j+1]?S.u[j+1].s:99999);if(t>=w.s&&t<e){const k=back((t-w.s)/.12);let z=w.h?104:88;c.font=z+'px MB';z=Math.min(z,900/c.measureText(w.w).width*z);at(c,540,1545,c=>txt(c,w.w,0,0,z,w.h?COL.y:'#fff'),.6+.4*k,w.h?-.03:0)}}}
// ---------- personnages (pieds en 0,0 ; environ 800 de haut)
const SK='#f9dcbc',WHO={
 gerard:{vest:'#ff7f1c',arm:'#86b0e4',leg:'#2b3768',shoe:'#7b4a28',hat:'#fafaf6',gl:1,mo:'#a3a4aa',br:'#77777f'},
 cliente:{body:'#7b57c4',arm:'#7b57c4',leg:'#5b6788',shoe:'#fff',hair:'#cb5228',long:1,br:'#a8431f'},
 voisin:{body:'#27a294',arm:'#27a294',leg:'#5b6788',shoe:'#fff',hair:'#8a4b22',br:'#6e3a18'},
 mamie:{body:'#e2739c',arm:'#e2739c',leg:'#6a5876',shoe:'#5a3d5c',hair:'#d5d6de',bun:1,gl:1,br:'#a9abb6'},
 baigneur:{body:SK,arm:SK,leg:SK,shoe:SK,hair:'#8a4b22',br:'#6e3a18'},
 toi:{body:'#e5a52c',arm:'#e5a52c',leg:'#39476f',shoe:'#efe6d8',hair:'#2f2233',curl:1,br:'#2f2233'},
 stag:{vest:'#b9dc34',arm:'#f4f4f8',leg:'#4a5a94',shoe:'#8a5a35',hat:'#ffcf1f',br:'#9a4a1e',fr:1},
 geo:{vest:'#2f74d8',arm:'#3a3a48',leg:'#2a2a38',shoe:'#5a3a22',hat:'#ffc21f',br:'#6e3a18',glove:'#e79a2f'},
 maire:{body:'#2c3560',arm:'#2c3560',leg:'#232a4c',shoe:'#1d1d2a',hair:'#b9bac4',br:'#8b8c98',mo:'#c4c5ce'},
 lea:{vest:'#3fae6a',arm:'#3a3a48',leg:'#2a2a38',shoe:'#5a3a22',hat:'#3f86e0',br:'#5d3514',long:1,hair2:'#5d3514',glove:'#e79a2f'},
 pro:{vest:'#f3c22b',arm:'#3a3a48',leg:'#2a2a38',shoe:'#5a3a22',hat:'#e0a515',br:'#5d3514',glove:'#e79a2f'}};
const EX={sleep:{m:'flat',lid:.96,b:4},chew:{m:'smirk',close:1,b:-8},smile:{m:'open',b:0},happy:{m:'big',b:-8,close:1},smug:{m:'smirk',lid:.45,b:4},shock:{m:'tall',eye:1.2,pu:.42,b:-34,long:1},worry:{m:'wob',b:-14,tilt:-1,pu:.75},angry:{m:'flat',b:12,tilt:1,lid:.2},calm:{m:'flat',lid:.22,b:0},bored:{m:'flat',lid:.5,b:-2},grit:{m:'grit',b:-10,tilt:-1,pu:.6,eye:1.1},proud:{m:'open',lid:.3,b:-8}};
const POSE={hip:[215,-300,118,-190],up:[250,-330,210,-640],hold:[230,-270,250,-420],point:[230,-330,300,-470],head:[265,-470,170,-600],down:[205,-300,165,-175],cheer:[250,-420,225,-720],glass:[215,-250,205,-430]};
function arm(c,w,pose,side,front,item,t,bf=0){let[ex,ey,hx,hy]=Array.isArray(pose)?pose:POSE[pose]||POSE.hip;const sx=front?95:108,p=P(p=>{p.moveTo(side*sx,-365);p.quadraticCurveTo(side*ex,ey,side*hx,hy)});
 line(c,p,w.arm,50+bf*44,11);if(bf>.2){c.save();const mx=side*(sx*.25+ex*.5+hx*.25),my=-365*.25+ey*.5+hy*.25;c.strokeStyle='rgba(20,16,60,.35)';c.lineWidth=8;c.beginPath();c.arc(mx,my,30*bf,PI*.1,PI*.75);c.stroke();c.restore()}c.save();c.translate(side*4,9);c.strokeStyle='rgba(20,16,60,.13)';c.lineWidth=20;c.stroke(p);c.restore();
 at(c,side*hx,hy,c=>{if(item)item(c);const g=w.glove||SK;if(pose==='head'||pose==='cheer'&&!item||pose==='point')for(const a of[-.55,0,.55])sh(c,ell(sin(a)*30*1.1,-cos(a)*34,13),g,{lw:8,s:0});sh(c,ell(0,0,33),g,{lw:10,s:9})})}
// casque de chantier : kx = largeur, ky = hauteur (1 = normal), bord posé à y=-54
function hat(c,col,kx=1,ky=1){const y0=-54-24*Math.min(ky,2.2),X=158*kx,T=-54-250*ky,lw=11*Math.max(.7,Math.min(1.4,kx)),h=Math.min(ky,2.2);
 const D=P(p=>{p.moveTo(-X,y0);p.bezierCurveTo(-X*.95,T,X*.95,T,X,y0);p.closePath()});sh(c,D,col,{s:22*Math.min(kx,3),lw});c.save();c.clip(D);const t=y0+(T-y0)*.88;c.fillStyle='rgba(120,130,165,.32)';c.fillRect(-13*kx,t,26*kx,y0-t);for(const k of[-1,1])c.fill(poly(k*52*kx,t,k*62*kx,t,k*82*kx,y0+20,k*68*kx,y0+20));c.restore();
 c.save();c.clip(D);c.strokeStyle='rgba(255,255,255,.85)';c.lineWidth=15*Math.min(kx,2.4);c.lineCap='round';c.beginPath();c.ellipse(0,y0,128*kx,(y0-T)*.6,0,PI*1.12,PI*1.3);c.stroke();c.restore();c.strokeStyle=K;c.lineWidth=lw;c.stroke(D);sh(c,rr(-190*kx,-54-42*h,380*kx,42*h,21*h),col,{s:8,lw})}
function person(c,id,o){const w=WHO[id],t=o.t||0,e=EX[o.e||'smile'],tk=o.talk||0,s=o.s??.93,ph=(o.ph??id.length)*1.7,bob=sin(t*3.2+ph)*4;
 c.save();c.translate(o.x,(o.y??1450)-(o.jump||0));if(o.rot)c.rotate(o.rot);c.scale(s*(o.flip?-1:1),s);
 if(!o.noshadow){c.save();c.translate(0,(o.jump||0)/s);const g=c.createRadialGradient(0,0,10,0,0,210);g.addColorStop(0,'rgba(15,10,40,.38)');g.addColorStop(1,'rgba(15,10,40,0)');c.scale(1,.18);c.fillStyle=g;c.beginPath();c.arc(0,0,210,0,TAU);c.fill();c.restore()}
 const hy=-560+bob+(o.sink||0),long=e.long?38:0;
 if(w.long){sh(c,P(p=>{p.moveTo(-150,hy-60);p.bezierCurveTo(-215,hy+120,-205,hy+210,-165,hy+290);p.quadraticCurveTo(0,hy+225,165,hy+290);p.bezierCurveTo(205,hy+210,215,hy+120,150,hy-60);p.closePath()}),w.hair||w.hair2)}
 // jambes
 for(const k of[-1,1]){const wk=o.walk?sin(o.walk*11+(k>0?PI:0))*36:0;line(c,P(p=>{p.moveTo(k*46,-180);p.quadraticCurveTo(k*46+14+wk*.4,-100,k*50+wk,-34)}),w.leg,62,11);sh(c,P(p=>{const x=k*50+wk;p.moveTo(x-42,0);p.lineTo(x-42,-42);p.lineTo(x+20,-44);p.quadraticCurveTo(x+74,-30,x+74,0);p.closePath()}),w.shoe,{lw:10,s:8})}
 arm(c,w,o.l||'hip',-1,0,o.li,t,o.buff);
 // corps
 const B=P(p=>{p.moveTo(-104,-395+bob*.5);p.quadraticCurveTo(0,-430,104,-395+bob*.5);p.lineTo(124,-250);p.quadraticCurveTo(126,-166,62,-158);p.quadraticCurveTo(0,-150,-62,-158);p.quadraticCurveTo(-126,-166,-124,-250);p.closePath()});
 c.save();c.translate(0,-160);c.scale(1+(o.buff||0)*.3,1+(o.buff||0)*.1);c.translate(0,160);
 sh(c,B,w.vest||w.body,{s:26});if(w.vest){c.save();c.clip(B);c.fillStyle='#ffe3b8';c.fillRect(-140,-306,280,30);c.fillRect(-140,-240,280,30);c.fillStyle='rgba(20,16,40,.17)';c.fillRect(92,-420,60,300);c.fillStyle='rgba(30,20,30,.6)';c.fillRect(-4,-420,8,280);c.restore();c.strokeStyle=K;c.lineWidth=11;c.stroke(B)}c.restore();
 // tete
 c.save();c.translate(0,hy);c.rotate((o.tilt||0)+sin(t*2.1+ph)*.012);
 for(const k of[-1,1])if(!w.long)sh(c,ell(k*152,26,27,42),SK,{lw:10,s:8});
 sh(c,P(p=>{p.moveTo(-150,0);p.bezierCurveTo(-150,-205,150,-205,150,0);p.bezierCurveTo(152,110+long,85,192+long,0,194+long);p.bezierCurveTo(-85,192+long,-152,110+long,-150,0)}),o.red?'#f49a7c':SK,{s:26});
 for(const k of[-1,1]){const g=c.createRadialGradient(k*98,62,4,k*98,62,48);g.addColorStop(0,'rgba(255,120,95,.55)');g.addColorStop(1,'rgba(255,120,95,0)');c.fillStyle=g;c.fillRect(k*98-50,12,100,100)}
 if(w.fr){c.fillStyle='rgba(190,95,40,.55)';for(const k of[-1,1])for(const[a,b]of[[78,58],[98,70],[112,54]]){c.beginPath();c.arc(k*a+4,b,5.5,0,TAU);c.fill()}sh(c,poly(-120,-60,-60,-62,-84,-22,-104,-46,-132,-16),'#c8642a',{lw:8,s:0});}
 const lx=(o.look||0)*15,ly=(o.lookY||0)*12,blink=((t+ph*.37)%3.3)<.11&&!e.long;
 for(const k of[-1,1]){const x=k*52+4,E=(e.eye||1),y=-8;if(e.close||blink){c.strokeStyle=K;c.lineWidth=10;c.beginPath();c.arc(x,y+12,30,PI*1.12,PI*1.88);c.stroke()}else{const q=ell(x,y,43*E,48*E);sh(c,q,'#fff',{lw:9,s:0});c.save();c.clip(q);c.fillStyle=K;c.beginPath();c.arc(x+lx-k*4,y+ly+3,21*(e.pu||1),0,TAU);c.fill();c.fillStyle='#fff';c.beginPath();c.arc(x+lx-k*4-6*(e.pu||1),y+ly-5*(e.pu||1),6.5*(e.pu||1),0,TAU);c.fill();if(e.lid){c.fillStyle=SK;c.fillRect(x-60,y-70,120,70-48+96*e.lid);c.fillStyle=K;c.fillRect(x-60,y-48+96*e.lid-4,120,9)}c.restore();c.strokeStyle=K;c.lineWidth=9;c.stroke(q)}
  if(w.gl){c.strokeStyle='#2c2a3a';c.lineWidth=9;c.beginPath();c.arc(x,y+2,57,0,TAU);c.stroke();c.beginPath();c.moveTo(x+k*57,y);c.lineTo(k*148,y-8);c.lineWidth=7;c.stroke()}}
 // casque / cheveux
 if(w.hat&&!o.bald){c.save();c.translate(0,-Math.max(0,1-(o.hy||1))*122);hat(c,w.hat,o.hx||1,o.hy||o.hx||1);c.restore()}
 if(w.hair){const y=0;sh(c,P(p=>{p.moveTo(-158,-10);p.bezierCurveTo(-178,-215,178,-215,158,-10);p.quadraticCurveTo(128,-52,108,-84);p.quadraticCurveTo(70,-52,20,-86);p.quadraticCurveTo(-20,-52,-66,-84);p.quadraticCurveTo(-120,-60,-158,-10);p.closePath()}),w.hair,{s:22});if(w.bun)sh(c,ell(0,-196,56,46),w.hair);else if(w.curl){for(const[a,b,r]of[[-128,-70,46],[-96,-128,52],[-30,-166,56],[48,-164,54],[108,-118,50],[136,-60,42]])sh(c,ell(a,b,r),w.hair,{lw:10,s:6});c.fillStyle=w.hair;c.beginPath();c.ellipse(4,-104,112,44,0,0,TAU);c.fill()}else sh(c,P(p=>{p.moveTo(-34,-160);p.bezierCurveTo(-30,-225,20,-236,44,-206);p.bezierCurveTo(16,-206,20,-184,30,-158);p.closePath()}),w.hair,{lw:10,s:6});c.strokeStyle='rgba(255,255,255,.35)';c.lineWidth=14;c.beginPath();c.arc(0,-10,125,PI*1.18,PI*1.36);c.stroke()}
 for(const k of[-1,1]){c.save();c.translate(k*54+4,-72+(e.b||0));c.rotate(k*(e.tilt||-.35)*-.0+k*(e.tilt?e.tilt*.33:-.1));line(c,P(p=>{p.moveTo(-32,4);p.quadraticCurveTo(0,-12,32,4)}),o.brow||w.br,15,8);c.restore()}
 // bouche
 const my=(w.mo?96:84),op=tk;c.save();c.translate(4,my);
 const mouth=(wd,h)=>{const q=P(p=>{p.moveTo(-wd,0);p.quadraticCurveTo(0,10,wd,0);p.bezierCurveTo(wd,h*1.25,-wd,h*1.25,-wd,0);p.closePath()});c.fillStyle='#7c1420';c.fill(q);c.save();c.clip(q);c.fillStyle='#fff';c.fillRect(-wd,-4,wd*2,14);c.fillStyle='#ef6b78';c.beginPath();c.ellipse(0,h*1.0,wd*.6,h*.38,0,0,TAU);c.fill();c.restore();c.strokeStyle=K;c.lineWidth=9;c.lineJoin='round';c.stroke(q)};
 const m=e.m;if(m==='tall'){const h=62+op*28,q=P(p=>{p.moveTo(-40,0);p.quadraticCurveTo(0,-14,40,0);p.bezierCurveTo(44,h*1.35,-44,h*1.35,-40,0)});c.fillStyle='#7c1420';c.fill(q);c.save();c.clip(q);c.fillStyle='#ef6b78';c.beginPath();c.ellipse(0,h,26,22,0,0,TAU);c.fill();c.restore();c.strokeStyle=K;c.lineWidth=9;c.stroke(q)}
 else if(m==='grit'){const q=rr(-46,2,92,34+op*14,14);c.fillStyle='#fff';c.fill(q);c.strokeStyle=K;c.lineWidth=5;for(let i=-1;i<2;i++){c.beginPath();c.moveTo(i*23,2);c.lineTo(i*23,36+op*14);c.stroke()}c.lineWidth=9;c.stroke(q)}
 else if(op>.12)mouth(m==='big'?56:40,18+op*52);
 else if(m==='open')mouth(48,46);else if(m==='big')mouth(60,62);
 else{c.strokeStyle=K;c.lineWidth=9;c.lineCap='round';c.beginPath();if(m==='smirk'){c.moveTo(-32,14);c.quadraticCurveTo(10,30,40,2)}else if(m==='wob'){c.moveTo(-36,24);c.quadraticCurveTo(0,-4,36,24)}else{c.moveTo(-28,14);c.lineTo(28,14)}c.stroke()}c.restore();
 // barbe qui pousse
 if(o.beard>0){const b=o.beard;sh(c,P(p=>{p.moveTo(-128,70);p.bezierCurveTo(-150,170+b*260,-60,190+b*560,10,200+b*600);p.bezierCurveTo(70,190+b*540,150,170+b*250,128,70);p.quadraticCurveTo(95,150,48,150);p.quadraticCurveTo(4,172,-40,150);p.quadraticCurveTo(-95,150,-128,70);p.closePath()}),'#f0f0f4',{s:26});c.strokeStyle='rgba(120,120,150,.45)';c.lineWidth=6;for(let i=-2;i<3;i++){c.beginPath();c.moveTo(i*34,190);c.quadraticCurveTo(i*36+10*sin(t*3+i),190+b*170,i*18+6,190+b*330);c.stroke()}}
 if(w.mo)sh(c,P(p=>{p.moveTo(4,52);p.bezierCurveTo(40,34,84,54,102,100);p.quadraticCurveTo(50,104,4,82);p.quadraticCurveTo(-46,104,-96,100);p.bezierCurveTo(-76,54,-34,34,4,52);p.closePath()}),o.beard>0?'#dcdce2':w.mo,{lw:9,s:10});
 sh(c,ell(6,42,w.mo?25:15,w.mo?23:13),w.mo?'#f5b08c':'#f3bd97',{lw:8,s:7});
 if(o.sweat)for(let i=0;i<5;i++){const a=(t*.8+i*.37)%1;drop(c,[-135,140,-120,125,-60][i],[10,30,70,85,150][i]+a*55,.55,1-a*.3)}
 if(o.head)o.head(c);c.restore();
 arm(c,w,o.r||'hip',1,1,o.ri,t,o.buff);if(o.top)o.top(c);c.restore()}
function drop(c,x,y,s=1,a=1){c.save();c.globalAlpha*=a;at(c,x,y,c=>sh(c,P(p=>{p.moveTo(0,-34);p.bezierCurveTo(10,-14,24,-4,24,12);p.arc(0,12,24,0,PI);p.bezierCurveTo(-24,-4,-10,-14,0,-34)}),'#5db7ee',{lw:8,s:6}),s);c.restore()}
// ---------- objets
const I={
hammer:(r=.35)=>c=>at(c,0,0,c=>{sh(c,rr(-15,-190,30,240,13),'#c98a4a',{s:7});sh(c,P(p=>{p.moveTo(-78,-250);p.lineTo(58,-250);p.lineTo(58,-172);p.lineTo(-52,-172);p.quadraticCurveTo(-92,-200,-78,-250);p.closePath()}),'#aab4c6',{s:14});sh(c,rr(52,-262,34,102,8),'#8f9ab0',{s:8})},1,r),
flute:(t=0,full=1)=>c=>{sh(c,P(p=>{p.moveTo(-26,-150);p.lineTo(26,-150);p.quadraticCurveTo(26,-46,0,-34);p.quadraticCurveTo(-26,-46,-26,-150);p.closePath()}),'#eaf6ff',{lw:8,s:0});if(full){c.fillStyle='#ffd85e';c.fill(P(p=>{p.moveTo(-21,-122);p.lineTo(21,-122);p.quadraticCurveTo(20,-54,0,-43);p.quadraticCurveTo(-20,-54,-21,-122)}));c.fillStyle='#fff';for(let i=0;i<4;i++){c.beginPath();c.arc(sin(i*9)*11,-58-((t*50+i*17)%60),3.4,0,TAU);c.fill()}}c.strokeStyle=K;c.lineWidth=8;c.beginPath();c.moveTo(0,-34);c.lineTo(0,34);c.moveTo(-22,38);c.lineTo(22,38);c.stroke()},
partyhat:(col='#ff4f7b')=>c=>{const p=poly(-62,-150,62,-150,8,-318);sh(c,p,col,{lw:10,s:14});c.save();c.clip(p);c.fillStyle='#ffd21f';for(const[x,y]of[[-20,-180],[26,-176],[2,-228],[8,-276]]){c.beginPath();c.arc(x,y,11,0,TAU);c.fill()}c.restore();sh(c,ell(8,-322,20),'#ffd21f',{lw:8,s:6})},
snowcap:(k=1)=>c=>sh(c,P(p=>{p.moveTo(-150,-120);p.bezierCurveTo(-160,-150-120*k,-40,-170-150*k,0,-170-140*k);p.bezierCurveTo(60,-170-150*k,165,-150-110*k,150,-120);p.quadraticCurveTo(110,-150,70,-122);p.quadraticCurveTo(20,-155,-30,-124);p.quadraticCurveTo(-90,-150,-150,-120);p.closePath()}),'#fff',{s:18})};
function clock(c,x,y,r,h,m,o={}){at(c,x,y,c=>{sh(c,ell(0,0,112),'#c7963a',{s:12});sh(c,ell(0,0,92),'#fffbea',{lw:8,s:0});const g=c.createRadialGradient(0,0,20,0,0,92);g.addColorStop(0,'rgba(255,220,120,0)');g.addColorStop(1,'rgba(255,190,70,.35)');c.fillStyle=g;c.fill(ell(0,0,88));c.fillStyle=K;for(let i=0;i<12;i++)at(c,sin(i*PI/6)*74,-cos(i*PI/6)*74,c=>c.fillRect(-(i%3?2.5:4.5),-9,i%3?5:9,18),1,i*PI/6);
 c.save();c.lineCap='round';c.strokeStyle=K;const hh=(h%12+m/60)*PI/6,mm=m*PI/30;c.lineWidth=11;c.beginPath();c.moveTo(0,0);c.lineTo(sin(hh)*42,-cos(hh)*42);c.stroke();c.lineWidth=7;c.strokeStyle='#d6322a';c.beginPath();c.moveTo(-sin(mm)*14,cos(mm)*14);c.lineTo(sin(mm)*66,-cos(mm)*66);c.stroke();c.fillStyle=K;c.beginPath();c.arc(0,0,9,0,TAU);c.fill();c.restore();
 if(o.crack){c.strokeStyle=K;c.lineWidth=4;c.lineJoin='miter';c.beginPath();c.moveTo(40,-78);c.lineTo(28,-52);c.lineTo(46,-34);c.lineTo(30,-10);c.moveTo(46,-34);c.lineTo(66,-26);c.moveTo(28,-52);c.lineTo(8,-48);c.stroke()}},r/112,o.rot||0)}
function gear(c,x,y,r,n,a,col){at(c,x,y,c=>{const p=P(p=>{for(let i=0;i<n*4;i++){const q=i/(n*4)*TAU,R=(i%4===1||i%4===2)?r:r*.82;i?p.lineTo(cos(q)*R,sin(q)*R):p.moveTo(cos(q)*R,sin(q)*R)}p.closePath()});sh(c,p,col,{s:14});sh(c,ell(0,0,r*.5),'rgba(255,255,255,.22)',{lw:8,s:0});for(let i=0;i<4;i++){c.save();c.rotate(i*PI/2);c.fillStyle=K;c.fillRect(-4,-r*.5,8,r*.3);c.restore()}sh(c,ell(0,0,r*.2),'#5d6472',{lw:9,s:6})},1,a)}
function sandwich(c,x,y,s,r=0,bite=1){at(c,x,y,c=>{const top=P(p=>{p.moveTo(-190,-30);p.bezierCurveTo(-200,-130,-90,-135,0,-135);p.bezierCurveTo(90,-135,200,-130,190,-30);p.closePath()});
 sh(c,rr(-190,34,380,66,30),'#e0a052');sh(c,P(p=>{p.moveTo(-205,20);for(let i=0;i<8;i++)p.quadraticCurveTo(-180+i*51,62+(i%2)*12,-154+i*51,20);p.lineTo(200,-4);p.lineTo(-200,-4);p.closePath()}),'#6dbb3c',{lw:9,s:6});sh(c,rr(-186,-14,372,30,12),'#f0847c',{lw:9,s:5});sh(c,poly(-180,-26,180,-26,120,14,70,-18,-20,26,-90,-18),'#ffd33a',{lw:9,s:0});sh(c,top,'#eab062',{s:20});c.strokeStyle='#b5752e';c.lineWidth=9;for(const k of[-90,0,90]){c.beginPath();c.moveTo(k-24,-112);c.lineTo(k+22,-74);c.stroke()}},s,r)}
function dino(c,x,y,s,o={}){const t=o.t||0,G='#5fb04a',j=o.jaw||0;at(c,x,y,c=>{
 sh(c,P(p=>{p.moveTo(120,-330);p.bezierCurveTo(330,-330,420,-200,590,-250+sin(t*3)*30);p.bezierCurveTo(480,-90,300,-90,130,-130);p.closePath()}),G);
 for(const k of[1,0]){at(c,k?110:-40,0,c=>{sh(c,P(p=>{p.moveTo(-70,-230);p.bezierCurveTo(-90,-120,-40,-90,-50,-40);p.lineTo(-95,-34);p.quadraticCurveTo(-110,0,-80,0);p.lineTo(44,0);p.lineTo(40,-70);p.bezierCurveTo(100,-120,100,-240,50,-260);p.closePath()}),k?'#4c943a':G);for(let i=0;i<3;i++)sh(c,poly(-98+i*30,0,-84+i*30,-20,-70+i*30,0),'#fff',{lw:6,s:0})})}
 sh(c,P(p=>{p.moveTo(-120,-560);p.bezierCurveTo(-170,-420,-190,-220,-60,-160);p.bezierCurveTo(60,-110,220,-160,210,-320);p.bezierCurveTo(200,-440,90,-470,60,-590);p.closePath()}),G,{s:30});
 sh(c,P(p=>{p.moveTo(-126,-500);p.bezierCurveTo(-165,-400,-175,-240,-70,-180);p.bezierCurveTo(0,-200,-20,-330,-60,-400);p.closePath()}),'#d9edb0',{lw:0,s:0});
 if(o.vest){const V=P(p=>{p.moveTo(-140,-470);p.bezierCurveTo(-180,-380,-175,-270,-110,-215);p.quadraticCurveTo(60,-180,212,-300);p.bezierCurveTo(200,-420,100,-440,74,-520);p.quadraticCurveTo(-30,-470,-140,-470);p.closePath()});sh(c,V,'#ff7f1c',{s:24});c.save();c.clip(V);c.strokeStyle='#ffe3b8';c.lineWidth=32;for(const k of[0,85]){c.beginPath();c.moveTo(-200,-350+k);c.quadraticCurveTo(30,-300+k,260,-390+k);c.stroke()}c.restore();c.strokeStyle=K;c.lineWidth=11;c.stroke(V)}
 for(const k of[0,1])at(c,-120+k*60,-405+k*22,c=>{line(c,P(p=>{p.moveTo(0,0);p.quadraticCurveTo(-34,34,-74,14-(o.armUp||0)*50+sin(t*8+k)*6)}),k?G:'#4c943a',26,9);if(k&&o.item)at(c,-78,10-(o.armUp||0)*50,o.item)});
 at(c,-40,-620,c=>{c.rotate(-j*.12+sin(t*2.4)*.02);
  sh(c,P(p=>{p.moveTo(70,10);p.lineTo(-250,42+j*70);p.quadraticCurveTo(-262,92+j*84,-200,100+j*76);p.quadraticCurveTo(20,130+j*30,100,60);p.closePath()}),G,{s:14});
  if(j>.05){c.fillStyle='#7c1420';c.fill(poly(-10,20,-238,30,-236,56+j*66,30,40));c.fillStyle='#ef6b78';c.beginPath();c.ellipse(-120,48+j*48,82,15+j*8,-.06-j*.16,0,TAU);c.fill()}
  sh(c,P(p=>{p.moveTo(110,60);p.bezierCurveTo(150,-60,110,-190,-30,-190);p.bezierCurveTo(-110,-190,-120,-110,-190,-100);p.bezierCurveTo(-290,-95,-300,10,-250,36);p.lineTo(20,36);p.closePath()}),G,{s:26});
  for(let i=0;i<7;i++)sh(c,poly(-246+i*36,34,-212+i*36,34,-229+i*36,62),'#fff',{lw:6,s:0});
  c.fillStyle=K;c.beginPath();c.ellipse(-248,-44,8,12,.3,0,TAU);c.fill();
  sh(c,ell(-40,-112,44,48),'#fff',{lw:9,s:0});c.fillStyle=K;c.beginPath();c.arc(-52+(o.look||0)*12,-104,21,0,TAU);c.fill();c.fillStyle='#fff';c.beginPath();c.arc(-59+(o.look||0)*12,-112,7,0,TAU);c.fill();
  if(o.sweet){c.fillStyle='rgba(255,120,110,.5)';c.beginPath();c.ellipse(20,-30,34,22,0,0,TAU);c.fill()}else line(c,P(p=>{p.moveTo(-94,-176);p.lineTo(0,-150)}),'#3f7f30',14,7);
  if(o.head)o.head(c)});
 for(let i=0;i<4;i++)sh(c,poly(92+i*36,-560+i*78,150+i*36,-545+i*78,112+i*32,-500+i*78),'#f0a52e',{lw:8,s:6})},(o.flip?-1:1)*s,o.rot||0,s)}
function impact(c,x,y,t,s=1){if(t<0||t>.28)return;at(c,x,y,c=>{sh(c,P(p=>{for(let i=0;i<20;i++){const a=i/20*TAU,r=i%2?60:125;i?p.lineTo(cos(a)*r,sin(a)*r):p.moveTo(r,0)}p.closePath()}),'#ffd21f',{lw:10,s:0});c.fillStyle='#fff';c.fill(ell(0,0,40))},s*(.6+t*3),t*2)}
function firework(c,x,y,t,col,R=230,n=18){if(t<-.35||t>1.5)return;if(t<0){c.strokeStyle=col;c.lineWidth=8;c.lineCap='round';const k=(t+.35)/.35;c.beginPath();c.moveTo(x,lerp(1250,y,k));c.lineTo(x,lerp(1250,y,Math.max(0,k-.18)));c.stroke();return}const k=1-(1-cl(t/1.1))**3,a=cl(1.6-t*1.1);c.save();c.globalAlpha=a;c.strokeStyle=col;c.fillStyle='#fff';c.lineCap='round';for(let i=0;i<n;i++){const q=i/n*TAU,r=R*k*(i%2?1:.66),g=60*t*t;c.lineWidth=i%2?11:8;c.beginPath();c.moveTo(x+cos(q)*r*.72,y+sin(q)*r*.72+g*.7);c.lineTo(x+cos(q)*r,y+sin(q)*r+g);c.stroke();c.beginPath();c.arc(x+cos(q)*r,y+sin(q)*r+g,6,0,TAU);c.fill()}if(t<.12){c.globalAlpha=.8;c.beginPath();c.arc(x,y,90*(1-t*6),0,TAU);c.fill()}c.restore()}
function snow(c,t,n=60,front=1){c.fillStyle='#fff';for(let i=0;i<n;i++){const z=.5+rnd(i)*.9,y=(rnd(i+50)*2000+t*150*z)%2000-40,x=(rnd(i+99)*1160+sin(t*1.3+i)*26+1160)%1160-40;c.globalAlpha=.55+.4*rnd(i+7);c.beginPath();c.arc(x,y,4+z*5,0,TAU);c.fill()}c.globalAlpha=1}
function confetti(c,t,n=90){const C=['#ff4f7b','#ffd21f','#3bb24a','#62bff5','#fff'];for(let i=0;i<n;i++){const y=(rnd(i+3)*1900+t*(230+rnd(i)*190))%2000-60,x=rnd(i+20)*1080+sin(t*2+i)*40;c.fillStyle=C[i%5];at(c,x,y,c=>c.fillRect(-11,-7,22,14),1,t*4+i,cos(t*6+i))}}
module.exports={createCanvas,K,W,H,PI,TAU,sin,cos,cl,lerp,ez,back,rnd,P,poly,rr,ell,sh,line,at,txt,banner,subs,person,I,clock,gear,sandwich,dino,impact,firework,snow,confetti,hat,drop,COL};
