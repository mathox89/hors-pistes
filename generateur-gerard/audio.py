# usage: python3 audio.py ep/01.json -> out/<slug>.wav + out/<slug>.json
import json,sys,os,re,subprocess,numpy as np
from piper_tts import PiperVoice,SynthesisConfig
from scipy.signal import resample_poly,butter,sosfilt
SR=48000;FPS=30;R=np.random.default_rng(7)
V={'M':('siwis',None,1.0,.74),'t':('upmc',1,1.0,1.1),'s':('upmc',1,.93,1.14),'m':('siwis',None,1.02,.88),'n':('tom',None,.88,1.0),'g':('upmc',1,.95,.93),'c':('siwis',None,.9,1.06),'v':('upmc',1,.92,1.12),'p':('siwis',None,.92,1.0)}
# EDGE : les voix de la chaîne Chantier express (service en ligne). Mettre "voix":"tom" dans l'épisode pour les anciennes voix locales
EDGE={'e':('fr-CA-JeanNeural','+8%','+0Hz'),'h':('fr-CA-ThierryNeural','+4%','-8Hz'),'n':('fr-FR-HenriNeural','+10%','+0Hz'),'g':('fr-CH-FabriceNeural','+5%','+0Hz'),'v':('fr-BE-GerardNeural','+8%','+0Hz'),'c':('fr-FR-DeniseNeural','+8%','+0Hz'),'p':('fr-CA-SylvieNeural','+6%','+0Hz'),'m':('fr-BE-CharlineNeural','-4%','-25Hz')}
def edge(k,text):
    import edge_tts,time;v,r,h=EDGE[k];p=f'out/edge_{os.getpid()}.mp3'
    for i in range(4):
        try:edge_tts.Communicate(text,v,rate=r,pitch=h,proxy=os.environ.get('HTTPS_PROXY')).save_sync(p);break
        except Exception as e:
            if i==3:raise
            time.sleep(1+i)
    x=np.frombuffer(subprocess.run(['ffmpeg','-v','error','-i',p,'-ac','1','-ar',str(SR),'-f','f32le','-'],capture_output=True,check=True).stdout,np.float32).astype(float);os.remove(p)
    on=np.where(np.abs(x)>.02)[0];x=x[max(0,on[0]-600):on[-1]+1500]
    return x*.32/np.sqrt((x[np.abs(x)>.02]**2).mean())*.55,None
cache={}
def voice(k):
    m=V[k][0]
    if m not in cache:cache[m]=PiperVoice.load(f'../voices/{m}-medium/fr_FR-{m}-medium.onnx')
    return cache[m]
def tts(k,text):
    if k=='x':
        a=[tts(q,text) for q in 'cgv'] if VOIX!='edge' else [edge(q,text) for q in 'cgv'];m=max(len(y[0]) for y in a)
        return sum(np.pad(y[0]*g,(0,m-len(y[0]))) for y,g in zip(a,(.45,1.3,.35) if VOIX=='edge' else (.85,1.05,.6))),a[0][1]
    if VOIX=='edge' and k in EDGE:return edge(k,text)
    m,spk,ls,pitch=V[k];v=voice(k);out=[];ph=[]
    for c in v.synthesize(text,SynthesisConfig(speaker_id=spk,length_scale=ls*pitch,noise_scale=.5,noise_w_scale=.6)):
        out+= [c.audio_float_array,np.zeros(int(.10*c.sample_rate))];ph.append(c.phonemes);sr=c.sample_rate
    x=np.concatenate(out[:-1]);tgt=int(SR/pitch)
    x=resample_poly(x,SR//50,int(sr*pitch)//50)
    on=np.where(np.abs(x)>.02)[0];x=x[max(0,on[0]-600):on[-1]+1500]
    return x*.32/np.sqrt((x[np.abs(x)>.02]**2).mean())*.55,ph
ASR=None
def norm(s):
    import unicodedata
    s=s.lower().replace('trente','30').replace('vingt-trois heures cinquante-neuf','23h59').replace('deux','2').replace('trois','3')
    return re.sub(r'[^a-z0-9]','',unicodedata.normalize('NFD',s))
def best(k,text):
    # PRISES : garde chaque réplique déjà enregistrée
    import pickle,hashlib;os.makedirs('out/prises',exist_ok=True);p='out/prises/'+hashlib.md5(repr((k,text,EDGE.get(k) if VOIX=='edge' else V.get(k))).encode()).hexdigest()
    if os.path.exists(p):return pickle.load(open(p,'rb'))
    r=best0(k,text);pickle.dump(r,open(p,'wb'));return r
def best0(k,text):
    # garde la prise la mieux comprise par la reconnaissance vocale
    global ASR;import difflib
    if ASR is None:
        import sherpa_onnx;D='../asr/sherpa-onnx-whisper-small/small-';ASR=sherpa_onnx.OfflineRecognizer.from_whisper(encoder=D+'encoder.int8.onnx',decoder=D+'decoder.int8.onnx',tokens=D+'tokens.txt',language='fr',task='transcribe',num_threads=4)
    top=None
    for _ in range(1 if VOIX=='edge' and k in EDGE else 12 if len(text)<12 or k=='M' else 6):
        x,ph=tts(k,text);s=ASR.create_stream();s.accept_waveform(16000,resample_poly(np.pad(x,4800),1,3).astype(np.float32));ASR.decode_stream(s);h=s.result.text
        r=difflib.SequenceMatcher(None,norm(text),norm(h)).ratio()
        if top is None or r>top[0]:top=(r,x,ph,h)
        if r>.97:break
    print(round(top[0],2),text,'->',top[3]);return top[1],top[2]
def words(text,ph,x):
    toks=[w for w in text.split() if re.search(r'\w',w)]
    # durée proportionnelle aux phonèmes, calée sur les silences réels entre phrases
    sents=re.split(r'(?<=[.!?:])\s+',re.sub(r'\s+([!?:])',r'\1',text))
    e=np.sqrt(np.convolve(x**2,np.ones(960)/960,'same'));q=e<.012
    gaps=[];s=None
    for i in range(0,len(q),240):
        if q[i] and s is None:s=i
        if not q[i] and s is not None:
            if i-s>3000 and s>2000:gaps.append((s,i))
            s=None
    n=len(sents)-1;gaps=sorted(sorted(gaps,key=lambda g:g[0]-g[1])[:n])
    if len(gaps)<n:sents=[' '.join(sents)];gaps=[]
    b=[0]+[v for g in gaps for v in g]+[len(x)];res=[]
    for i,st in enumerate(sents):
        a,z=b[2*i],b[2*i+1];w=[t for t in st.split() if re.search(r'\w',t)]
        L=np.array([len(re.sub(r"[^\w]|(?<=\w)e(?=s?$)",'',t))+1.2 for t in w]);c=np.concatenate([[0],np.cumsum(L)/L.sum()])
        res+=[(t,(a+(z-a)*c[j])/SR,(a+(z-a)*c[j+1])/SR) for j,t in enumerate(w)]
    return res
T=lambda d:np.arange(int(d*SR))/SR
def bp(x,l,h):return sosfilt(butter(2,[l,h],'band',fs=SR,output='sos'),x)
def sw(f0,f1,d,p=1):t=T(d);f=f0*(f1/f0)**((t/d)**p);return np.sin(2*np.pi*np.cumsum(f)/SR)
def sfx(n):
    if n=='pop':return sw(380,900,.09)*np.exp(-T(.09)*22)*.5
    if n=='whoosh':t=T(.35);return bp(R.normal(size=len(t)),500,2600)*np.sin(np.pi*t/.35)**2*.5
    if n=='boing':t=T(.45);return np.sin(2*np.pi*np.cumsum(190+130*np.sin(2*np.pi*9*t)*np.exp(-5*t)+160*t)/SR)*np.exp(-6*t)*.5
    if n=='squash':t=T(.4);return (sw(420,60,.4)*.6+bp(R.normal(size=len(t)),200,1200)*.5)*np.exp(-7*t)*.7
    if n=='hit':t=T(.5);return (sw(170,45,.5)+.3*bp(R.normal(size=len(t)),100,3000))*np.exp(-8*t)*.8
    if n=='ding':t=T(.9);return sum(a*np.sin(2*np.pi*f*t) for f,a in((1319,.5),(1976,.35),(2637,.15)))*np.exp(-5*t)*.35
    if n=='wind':t=T(3.2);return bp(R.normal(size=len(t)),250,900)*(.6+.4*np.sin(2*np.pi*.7*t))*np.sin(np.pi*t/3.2)*.35
    if n=='creak':t=T(.6);return bp(np.sign(np.sin(2*np.pi*np.cumsum(70+50*np.sin(5*t))/SR)),500,2200)*np.sin(np.pi*t/.6)*.18
    if n=='meow':
        t=T(.7);f=520+260*np.sin(np.pi*(t/.7)**.8);p=np.cumsum(f)/SR
        return sum(np.sin(2*np.pi*k*p)/k**1.1*(1+.8*np.exp(-((k*f-1500)/600)**2)) for k in range(1,8))*np.sin(np.pi*t/.7)**.7*.16
    if n=='trombone':
        o=[]
        for i,(f,d) in enumerate(((233,.24),(220,.24),(208,.24),(196,.7))):
            t=T(d);p=np.cumsum(f*(1+.012*np.sin(2*np.pi*6*t)*(i==3)))/SR;o.append(sum(np.sin(2*np.pi*k*p)/k for k in range(1,9))*np.minimum(1,t*40)*np.minimum(1,(d-t)*18)*.13)
        return np.concatenate(o)
    if n=='snore':t=T(1.1);return bp(R.normal(size=len(t))*(.5+.5*np.sign(np.sin(2*np.pi*31*t))),120,900)*np.sin(np.pi*t/1.1)**1.5*.7
    if n=='crunch':t=T(.32);return bp(R.normal(size=len(t))*(R.random(len(t))>.93),700,6500)*np.exp(-((t-.05)/.09)**2)*3.2
    if n=='thud':t=T(.25);return (sw(130,50,.25)+.4*bp(R.normal(size=len(t)),100,900))*np.exp(-t*16)*.7
    if n=='boom':t=T(1.3);return (sw(95,32,1.3)*1.1+bp(R.normal(size=len(t)),60,1800)*.9)*np.exp(-t*4)*.8
    if n=='splash':t=T(.8);return bp(R.normal(size=len(t)),500,5200)*np.exp(-t*5)*np.minimum(1,t*50)*.75
    if n=='glou':t=T(2);y=sum(np.where((t>d)&(t<d+.16),np.sin(2*np.pi*(260*(t-d)+1500*(t-d)**2))*np.sin(np.pi*((t-d)/.16).clip(0,1)),0) for d in np.arange(0,1.8,.17));return y*.42
    if n=='piqueur':t=T(1.7);return bp(R.normal(size=len(t)),90,2600)*np.exp(-((t*17)%1)*5)*np.minimum(1,(1.7-t)*8)*.95
    if n=='zap':t=T(.7);return (np.sign(np.sin(2*np.pi*50*t))*.4+bp(R.normal(size=len(t))*(R.random(len(t))>.96),1500,9000)*2)*np.exp(-t*5)*.5
    if n=='coin':
        y=np.zeros(int(.6*SR))
        for d in(0,.24):
            t=T(.18);f=430-500*t;k=int(d*SR);y[k:k+len(t)]+=bp(np.sign(np.sin(2*np.pi*np.cumsum(f)/SR)),700,2600)*np.sin(np.pi*t/.18)*.5
        return y
    if n=='rumble':t=T(3.4);return (np.sin(2*np.pi*np.cumsum(44+5*np.sin(2*np.pi*.8*t))/SR)*.7+np.sin(2*np.pi*88*t)*.3+bp(R.normal(size=len(t)),50,260)*1.2)*np.sin(np.pi*t/3.4)**.7*.75
    if n=='chime':
        t=T(2);return sum(np.sin(2*np.pi*f*(t-i*.075))*np.exp(-(t-i*.075).clip(0)*4)*(t>i*.075) for i,f in enumerate((1047,1319,1568,1976,2093,2637,3136)))*.13
    if n=='sifflet':t=T(2.2);f=420*2**(t/2.2*2.3)*(1+.015*np.sin(2*np.pi*7*t));return np.sin(2*np.pi*np.cumsum(f)/SR)*np.minimum(1,t*20)*np.minimum(1,(2.2-t)*8)*.22
    if n=='fanfare':
        x=np.zeros(int(2.4*SR))
        for d,q,fs in((0,.16,(523,)),(.18,.16,(523,)),(.36,.16,(523,)),(.54,.5,(659,523)),(1.06,.2,(587,440)),(1.28,1.05,(784,659,523))):
            t=T(q);y=sum(sum(np.sin(2*np.pi*f*k*t)/k for k in range(1,8)) for f in fs)*np.minimum(1,t*60)*np.minimum(1,(q-t)*14)*.085;i=int(d*SR);x[i:i+len(y)]+=y
        return x
    if n=='rain':t=T(4.6);return (bp(R.normal(size=len(t)),900,6500)*.16+bp(R.normal(size=len(t))*(R.random(len(t))>.997),1200,5000)*1.2)*np.minimum(1,t*3)*np.minimum(1,(4.6-t)*2.2)*.26
    if n=='bell':t=T(1.3);return sum(np.sin(2*np.pi*f*(t-d))*np.exp(-(t-d)*4)*(t>d) for f,d in((988,0),(1976,0),(784,.42),(1568,.42)))*.22
    if n=='drip':t=T(.28);f=700+1500*np.clip(t/.05,0,1)**2;return np.sin(2*np.pi*np.cumsum(f)/SR)*np.exp(-t*24)*.55
    if n=='purr':t=T(1.6);return bp(R.normal(size=len(t)),60,420)*(.5+.5*np.sin(2*np.pi*24*t))*np.sin(np.pi*t/1.6)*.5
    if n=='birds':
        t=T(3);y=np.zeros(len(t))
        for d in(.2,.42,.62,1.5,1.7,2.3):
            q=T(.13);k=int(d*SR);y[k:k+len(q)]+=np.sin(2*np.pi*np.cumsum(3100+900*np.sin(2*np.pi*13*q))/SR)*np.sin(np.pi*q/.13)*.14
        return y
    if n=='tick':t=T(.06);return np.sin(2*np.pi*1900*t)*np.exp(-t*110)*.35
    if n=='clang':t=T(.7);return sum(np.sin(2*np.pi*f*t)*np.exp(-t*d) for f,d in((523,6),(1187,8),(2093,11),(3170,14)))*.16+(bp(R.normal(size=len(t)),300,5000)*np.exp(-t*60))*.8
    if n=='crack':t=T(.3);return bp(R.normal(size=len(t))*(R.random(len(t))>.985),900,6000)*np.exp(-t*8)*6
    if n=='spin':d=2.6;t=T(d);r=6+30*(t/d)**.7;p=np.cumsum(r)/SR;return ((np.sin(2*np.pi*1500*t)*np.exp(-(p%1)*14))*.2+sw(200,1500,d)*.10)*np.minimum(1,(d-t)*8)
    if n=='roar':d=1.25;t=T(d);f=95+60*np.sin(np.pi*t/d)+9*np.sin(2*np.pi*23*t);x=np.sign(np.sin(2*np.pi*np.cumsum(f)/SR))*.5+R.normal(size=len(t))*.6;return bp(x,90,1500)*np.sin(np.pi*(t/d)**.6)**.8*.75
    if n=='gong':t=T(3);return sum(a*np.sin(2*np.pi*f*t)*np.exp(-t*k) for f,a,k in((196,.5,1.2),(392,.3,1.8),(466,.2,2.2),(784,.12,3)))*.7
    if n=='bang':
        t=T(1.1);a=np.arange(len(t));y=bp(R.normal(size=len(t)),60,900)*np.exp(-t*7)*1.2;c=bp(R.normal(size=len(t))*(R.random(len(t))>.997),2500,9000)*np.exp(-t*3)*3*(t>.18);return (y+c)*.6
    if n=='cheer':
        d=2.6;t=T(d);y=0
        for _ in range(14):
            f=R.uniform(220,620)*(1+.12*np.sin(2*np.pi*R.uniform(.5,1.6)*t+R.uniform(0,6)));p=np.cumsum(f)/SR;y=y+sum(np.sin(2*np.pi*k*p)/k for k in(1,2,3,4))*np.sin(np.pi*np.clip(t/d,0,1))**.6
        return bp(y+R.normal(size=len(t))*2,350,3000)*.035
    raise KeyError(n)
def pluck(f,d,g):t=T(d);return g*sum(np.sin(2*np.pi*f*k*t)*np.exp(-t*(5+3*k))/k for k in(1,2,3,4))
def music(L):
    b=60/116;x=np.zeros(L+SR*3);hz=lambda m:440*2**((m-69)/12)
    ch=[(48,(64,67,72)),(45,(64,69,72)),(41,(65,69,72)),(43,(62,67,71))];mel=[76,79,0,76,74,0,72,0, 76,0,72,69,0,72,0,0, 77,0,76,77,79,0,81,0, 79,77,76,74,0,71,74,0]
    i=0
    while i*b/2*SR<L:
        k=i%32;c=ch[k//8];p=int(i*b/2*SR)
        def add(y):x[p:p+len(y)]+=y
        if k%4==0:add(pluck(hz(c[0] if k%8==0 else c[0]+7-(12 if c[0]>45 else 0)),.5,.5))
        if k%4==2:[add(pluck(hz(m),.25,.12)) for m in c[1]]
        if mel[k] and (i//32)%2==1:add(pluck(hz(mel[k]),.35,.16))
        if k%2==1:t=T(.04);add(bp(R.normal(size=len(t)),5000,12000)*np.exp(-t*90)*.10)
        i+=1
    return x[:L]
def calme(L):
    b=60/74;hz=lambda m:440*2**((m-69)/12);x=np.zeros(L+SR*6);i=0
    ch=[(45,(60,64,67,71)),(41,(60,64,65,69)),(48,(59,64,67,71)),(43,(59,62,65,69))];mel=[76,0,74,72,0,0,71,0,72,0,0,69,0,67,0,0,76,0,79,76,0,0,74,0,71,0,72,74,0,0,0,0]
    def piano(f,d,g):t=T(d);return g*sum(np.sin(2*np.pi*f*k*t)*np.exp(-t*(1.6+1.1*k))/k**1.6 for k in(1,2,3,4,5))*np.minimum(1,t*120)
    while i*b/2*SR<L:
        k=i%32;c=ch[k//8];p=int(i*b/2*SR)
        def add(y,o=0):q=p+int(o*SR);x[q:q+len(y)]+=y
        if k%8==0:add(piano(hz(c[0]),3.2,.5))
        if k%8==5:add(piano(hz(c[0]+7),1.6,.22))
        if k%8 in(2,6):[add(piano(hz(m),1.8,.11),j*.018) for j,m in enumerate(c[1])]
        if mel[k]:add(piano(hz(mel[k]),1.8,.24))
        i+=1
    return x[:L]
def auld(L):
    b=60/126;hz=lambda m:440*2**((m-69)/12);x=np.zeros(L+SR*4)
    M=[(60,1),(65,1.5),(65,.5),(65,1),(69,1),(67,1.5),(65,.5),(67,1),(69,1),(65,1.5),(65,.5),(69,1),(72,1),(74,3),(74,1),(72,1.5),(69,.5),(69,1),(65,1),(67,1.5),(65,.5),(67,1),(69,1),(65,1.5),(62,.5),(62,1),(60,1),(65,3)]
    B=[53,48,53,58,53,48,58,53];t=0;i=0
    while t*SR<L:
        p,d=M[i%len(M)]
        for g,o in((.34,0),(.14,12)):y=pluck(hz(p+o),min(1.2,d*b*1.4),g);k=int(t*SR);x[k:k+len(y)]+=y
        t+=d*b;i+=1
    t=b;j=0
    while t*SR<L:
        r=B[(j//4)%8];k=int(t*SR);y=pluck(hz(r-12 if j%4==0 else r),.4,.4) if j%2==0 else sum(pluck(hz(r+o),.25,.1) for o in(12,16,19));x[k:k+len(y)]+=y;t+=b;j+=1
    return x[:L]
ep=json.load(open(sys.argv[1]));CALME=ep.get('style')=='calme';VOIX=ep.get('voix','edge')
if CALME:V['n']=('tom',None,1.0,.97)
sh=[];vo=[];ev=[];t=0;env={}
for s in ep['shots']:
    st=t;t+=s.get('lead',.16);U=[]
    for l in s['say']:
        k,txt=l.split('|');hl=[re.sub(r'\W','',w) for h in re.findall(r'\*(.+?)\*',txt) for w in h.split()]
        clean=txt.replace('*','');x,ph=best(k,clean);ws=[]
        raw=[w for w in txt.split() if re.search(r'\w',w)];hot=False
        for r,(w,a,z) in zip(raw,words(clean,ph,x)):
            ws.append({'w':w.strip('.,:!?'),'h':'*' in r,'s':round(t+a,3),'e':round(t+z,3)})
        U.append({'v':k,'s':t,'e':t+len(x)/SR,'w':ws});vo.append((k,t,x));t+=len(x)/SR+(s.get('gap',.17) if l is not s['say'][-1] else .17)
    t+=s.get('tail',.22);t=max(t,st+s.get('dur',0));t=round(t*FPS)/FPS
    for n,u,d in s.get('sfx',[]):ev.append((n,max(0,U[int(u)]['s']+d if not isinstance(u,str) else U[int(u)]['e']+d)))
    sh.append({'s':st,'d':t-st,'u':U})
L=int(t*SR);v=np.zeros(L+SR);f=np.zeros(L+SR*4)
for k,p,x in vo:
    i=int(p*SR);v[i:i+len(x)]+=x
    e=env.setdefault(k,[0]*(round(t*FPS)+2))
    for j in range(0,len(x),SR//FPS):e[min(len(e)-1,int((p+j/SR)*FPS))]=round(float(min(1,np.sqrt((x[j:j+SR//FPS]**2).mean())/.24)),2)
for n,p in ev:y=sfx(n);i=int(p*SR);f[i:i+len(y)]+=y
v,f=v[:L],f[:L];m=calme(L)*.85 if CALME else music(L)
if 'auld' in ep:
    q=int(sh[ep['auld']]['s']*SR);m[q:]=auld(L-q)*1.15;m[q-9600:q]*=np.linspace(1,0,9600)
if 'calme_zone' in ep:
    q,z=(int(sh[i]['s']*SR) for i in ep['calme_zone']);k=calme(z-q)*.9;k[:4800]*=np.linspace(0,1,4800);k[-4800:]*=np.linspace(1,0,4800);m[q:z]=k
if 'coupe' in ep:q=int(sh[ep['coupe']]['s']*SR);m[q:]=0;m[q-2400:q]*=np.linspace(1,0,2400)
duck=np.convolve((np.abs(v)>.02).astype(float),np.ones(9600)/9600,'same').clip(0,1)
mix=v+f*.55+m*.30*(1-.45*duck);mix[-SR//3:]*=np.linspace(1,0,SR//3)
from scipy.io import wavfile
o='out/'+ep['slug'];wavfile.write(o+'.tmp.wav',SR,(mix*.5*32767).clip(-32767,32767).astype(np.int16));wavfile.write(o+'.voix.wav',SR,(v*.8*32767).clip(-32767,32767).astype(np.int16))
subprocess.run(['ffmpeg','-v','error','-y','-i',o+'.tmp.wav','-af','loudnorm=I=-14:TP=-1.5:LRA=7','-ar','48000',o+'.wav'],check=True)
json.dump({'slug':ep['slug'],'fps':FPS,'dur':t,'shots':sh,'env':env},open(o+'.json','w'),ensure_ascii=False)
print(round(t,1),'s');[print(round(s['s'],2),round(s['d'],2)) for s in sh]
