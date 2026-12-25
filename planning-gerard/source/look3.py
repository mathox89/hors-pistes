import re,html,base64,datetime,io,json
src=open('plan.py').read().split("n=0;ev=0;o=")[0];g={};exec(src,g)
P,DAYS,J=g['P'],g['DAYS'],['Lundi','Mardi','Mercredi','Jeudi','Vendredi','Samedi','Dimanche']
from PIL import Image
im=Image.open([__import__('glob').glob('/root/.claude/uploads/*/4234659c-image.jpg')][0][0]).convert('RGB').crop((0,640,1080,1760));b=io.BytesIO();im.save(b,'JPEG',quality=90)
cov=base64.b64encode(b.getvalue()).decode()
E='''🥶 🍄 💘 🔥 ☁️|🧱 🦆 🗼 💥 🥚|🐟 💧 😷 🦒 🏔️|🛝 💨 🏊 🏛️ 🛁|⚡ 🔌 🎨 🧀 🍞|⛏️ 🍳 🎆 🐧 🚿|🌘 🏠 🐸 🪜 🥏|✏️ 🎿 🎱 🧗 📖|🍽️ 🏉 📏 📮 👻|🧴 🗿 🎶 🪠 🛒|👷 ✈️ 🚨 🎅 🏆'''.split('|')
C={2:('#2f7fc4','#e4f0fa'),3:('#b5562b','#faebe3'),4:('#c23b76','#fbe7f0'),5:('#3d8b3d','#e8f4e6'),6:('#a97900','#fdf4d6'),7:('#0b8a9b','#e0f4f6'),8:('#c8432f','#fce9e5'),9:('#8a5a2e','#f6ece0'),10:('#c65f0a','#fdeedd'),11:('#4a5fae','#e9ecf8'),12:('#b3222e','#fbe6e7')}
def nb(s):
    for a,z in((' ?','\u00a0?'),(' !','\u00a0!'),(' :','\u00a0:'),(' »','\u00a0»'),('« ','«\u00a0')):s=s.replace(a,z)
    return html.escape(s,quote=False)
def f(w):return base64.b64encode(open(f'gen/node_modules/@fontsource/montserrat/files/montserrat-latin-{w}-normal.woff2','rb').read()).decode()
css=''.join('@font-face{font-family:M;font-weight:%d;src:url(data:font/woff2;base64,%s)}'%(w,f(w)) for w in(500,700,900))+'''
*{margin:0;box-sizing:border-box}html{-webkit-print-color-adjust:exact}body{width:420px;font:500 15px/1.42 M,"Noto Color Emoji",sans-serif;color:#1b1922;background:#fff}
.top{background:repeating-linear-gradient(90deg,#ffffff14 0 21px,transparent 21px 42px),var(--c);color:#fff;padding:26px 20px 22px}
.top h1{font:900 46px/1 M;letter-spacing:-1px}.top p{font:700 17px/1.2 M;margin-top:8px}
.cards{background:var(--l);padding:16px 14px 20px}
.card{background:#fff;border-radius:16px;padding:16px;margin-bottom:14px}.card:last-child{margin:0}
.hd{display:flex;gap:12px;align-items:center;margin-bottom:12px}.day{background:var(--c);color:#fff;border-radius:12px;width:70px;text-align:center;padding:8px 0 7px;flex:none}.day b{display:block;font:900 27px/1 M}.day span{font:700 11px/1 M}
.hd h2{font:900 18px/1.16 M;flex:1;text-wrap:balance}.em{font-size:38px;line-height:1;flex:none}
.ev{display:inline-block;background:#ffd21f;border-radius:6px;font:700 12px/1 M;padding:5px 8px;margin-bottom:6px}
.no{font:700 12px/1.2 M;color:#5b5766;margin-bottom:3px}.tip{background:#e5f5e6;color:#134a1d;border-radius:10px;padding:10px 12px;margin-top:11px;font-size:14px}.tip b,.q b{display:block;font:700 12.5px/1.3 M;margin-bottom:2px}
.q{margin-top:10px;padding:0 12px;font-weight:700;font-size:14.5px}.q b{color:#5b5766}
.cv{background:#ffd21f;padding:34px 22px 26px}.cv h1{font:900 53px/.98 M;letter-spacing:-2px}.cv p{font:700 18px/1.35 M;margin-top:14px}img{display:block;width:100%}
.sum{padding:26px 20px}.sum h1{font:900 34px/1.05 M;margin-bottom:16px}.m{margin-bottom:18px;break-inside:avoid}.m h3{font:900 18px/1 M;color:#fff;background:var(--c);border-radius:8px;padding:8px 12px;margin-bottom:6px}.r{display:flex;gap:10px;padding:4px 4px;font-size:14px;line-height:1.3;align-items:baseline}.r b{width:24px;text-align:right;flex:none;font-weight:900}.r span{flex:1}.r i{font-style:normal;flex:none}.r.x span{font-weight:700}.r.x span em{font-style:normal;background:#ffd21f;border-radius:4px;padding:1px 5px}'''

M={1:[(8,"Le trou sans fin","Métier : terrassier. On lui demande un petit trou pour une cave. Il ne sait pas s'arrêter. Il ressort en Australie, et un kangourou lui prend sa pelle.","Une tranchée étroite et profonde s'effondre sans prévenir : dès 1,30 m, on tient les parois.","Le plus gros trou que t'as creusé, c'était pour quoi ?","🦘","Terrassier"),
(18,"La pelleteuse au drive","Métier : conducteur d'engins, sur un chantier. « C'est comme une voiture. » Il sert les cafés avec le godet, puis part au drive en pelleteuse. Il emporte le menu, et le toit.","Formation et autorisation du patron obligatoires. Et personne autour de l'engin : le conducteur a des angles morts.","Tu saurais conduire une pelleteuse, toi ?","🚜","Conducteur d'engins 1 : le chantier"),
(26,"Il s'est muré dedans","Métier : maçon. Il monte un mur parfait. Puis deux, puis trois, puis quatre. Très fier, il cherche la porte. Il n'y en a pas, et il est à l'intérieur.","On croise les rangs : jamais deux joints l'un au-dessus de l'autre.","T'as déjà oublié un truc énorme, toi ?","🧱","Maçon")],
2:[(6,"Un caillou, chef !","Métier : conducteur d'engins, dans une carrière. La cliente veut un joli caillou pour son jardin. Gérard revient de la carrière avec la montagne. Le village n'a plus de vue.","Ceinture attachée, benne baissée avant de rouler, et on suit le sens de circulation.","Gros engins : t'as peur ou tu veux essayer ?","⛰️","Conducteur d'engins 2 : la carrière")],
3:[(12,"Le plat de spaghettis","Métier : ferrailleur. Il attache les barres « au feeling ». Ça fait un plat de spaghettis géant. Mamie arrive avec la sauce tomate.","Les fers restent à quelques centimètres du bord, grâce aux cales, et on met des bouchons sur les pointes.","Bolognaise ou carbonara ?","🍝","Ferrailleur")],
4:[(12,"La mauvaise maison","Métier : démolisseur. Il démolit tout en une matinée. Bravo ! Sauf que c'était au numéro 6, pas au 9. Il tenait le papier à l'envers.","Vérifier l'adresse, couper eau, gaz et courant, et chercher l'amiante avant de casser.","T'as déjà sonné à la mauvaise porte ?","🏚️","Démolisseur")],
5:[(12,"La statue du maire","Métier : tailleur de pierre. Il doit sculpter le maire. Un petit coup sur le nez, puis un autre. Le bloc de deux mètres finit en porte-clés. Le maire l'adore.","Masque adapté et taille à l'eau : la poussière de pierre abîme les poumons.","Tu voudrais une statue de qui ?","🗿","Tailleur de pierre")],
6:[(23,"Il a levé la mauvaise charge","Métier : grutier. Tout là-haut, il soulève la cabane des toilettes. Le chef était dedans. Il fait le tour du quartier et salue les voisins.","Personne sous la charge, jamais. Et quand le vent est trop fort, on arrête.","Tu monterais là-haut, toi ?","🏗️","Grutier")],
7:[(18,"Le moule à gâteau","Métier : coffreur-boiseur. Il fabrique le moule en bois d'un escalier, mais à l'envers. On décoffre : c'est un toboggan. Les enfants signent la pétition pour le garder.","De l'huile sur le bois avant de couler, sinon le béton reste collé au moule.","Escalier ou toboggan chez toi ?","🎂","Coffreur-boiseur")],
8:[(12,"Le toit est un bateau","Métier : charpentier, en bois. Il lit le plan à l'envers. La charpente est magnifique, mais c'est un bateau. Il pleut : la maison prend la mer.","On bloque la charpente en diagonale dès le début : sans ça, tout peut se coucher.","T'aurais appelé ton bateau comment ?","⛵","Charpentier 1 : le bois")],
9:[(5,"Le mur de vingt mètres","Métier : bancheur. Il serre ses deux grands panneaux de métal et coule le béton. Il oublie la fenêtre et la porte. Il peint un faux paysage, et un oiseau s'y cogne.","Les banches sont hautes et lourdes : on les stabilise tout de suite, à cause du vent.","Ta pièce la plus sombre, c'est laquelle ?","🐦","Bancheur")],
10:[(12,"Il danse avec le béton","Métier : constructeur en béton armé. On lui dit de faire vibrer le béton. Il met de la musique et danse dessus. Au matin, on compte ses pas : c'est la Macarena.","Une aiguille vibrante chasse les bulles d'air. Un béton plein de trous est moins solide.","Ta chanson pour travailler ?","🕺","Constructeur en béton armé")],
11:[(12,"L'eau du robinet a des bulles","Métier : canalisateur. Il branche le mauvais tuyau. Au robinet, tout le village a de la limonade. Personne ne veut qu'il répare.","Un grillage de couleur prévient sous terre : bleu pour l'eau, jaune pour le gaz, rouge pour l'électricité.","Tu voudrais quoi, au robinet ?","🫧","Canalisateur")],
12:[(12,"La tour Gérard","Métier : charpentier, en métal. Il doit monter un hangar. Il ne sait pas s'arrêter de visser : c'est la tour Eiffel. Il lui reste une seule vis, et il a un doute.","Harnais accroché en hauteur, et chaque boulon serré puis contrôlé.","Il te reste toujours une vis, toi aussi ?","🗼","Charpentier 2 : le métal")]}
JAN=[(3,"La facture (épisode 4)","La suite des shorts avec le voisin. Gérard doit 4 800 000 € d'impôts. Dans sa tirelire : 12 € et un bouton. Vidéo longue, horizontale.","Une borne ne se déplace pas. Il faut l'accord des deux voisins et un géomètre.","Tu ferais quoi avec un voisin comme Gérard ?","🧾","Déjà prête"),
(13,"Le casque géant","Plus tu te vantes, plus ton casque grossit. Celui de Gérard est minuscule. Un jour, il trouve un niveau magique...","Le casque se règle à ta tête : il doit tenir sans bouger.","Qui a le plus gros casque, dans ton équipe ?","⛑️","Commencée, à finir"),
(22,"Gérard s'installe chez toi","Il vient pour une petite fuite. Dix minutes, chef ! Vingt jours plus tard, il dort dans ton lit. Et le robinet goutte toujours.","Avant toute réparation, on coupe l'arrivée d'eau.","Et toi, tu l'aurais rappelé ?","🧳","Commencée, à finir"),
(30,"L'entraînement secret","Il te fait monter mille sacs. Vingt ans plus tard, tu arrêtes une maison d'une seule main. C'était un entraînement secret... ou la flemme ?","Dos droit, genoux pliés. Et si c'est lourd, on porte à deux.","Ton premier chef, il te faisait faire quoi ?","💪","Commencée, à finir")]
C[1]=('#5b4bb5','#ecebfa')
W=lambda b:f'<!doctype html><html lang=fr><meta charset=utf-8><title>Planning Gérard 2027</title><style>{css}</style><body>{b}'
pg=[W(f'<div class=cv><h1>Planning Gérard 2027</h1><p>73 vidéos, de janvier à décembre.<br>Avec la série « Gérard essaie tous les métiers ».</p></div><img src="data:image/jpeg;base64,{cov}">')]

css_=".jb{display:inline-block;background:#1b1922;color:#fff;border-radius:6px;font:700 12px/1.15 M;padding:5px 8px;margin-bottom:6px}.st{background:#dff3e1;color:#134a1d}.r em.k{background:#1b1922!important;color:#fff}.sum .m{margin-bottom:16px}.k{font-style:normal;background:#1b1922;color:#fff;border-radius:4px;padding:1px 5px}"
W0=W;W=lambda b:W0(b).replace('</style>',css_+'</style>');pg=[W(re.search('<body>(.*)',pg[0],re.S).group(1))]
S='<div class=sum><h1>L\'année en un coup d\'œil</h1>';tot=ev=mt=0;mts=[];pages=[];dates=[]
for m,nom,th in[(1,'Janvier','Le voisin et les métiers')]+[p[:3] for p in P]:
    L=[]
    if m>1:
        t=P[m-2][3];ems=E[m-2].split(' ')
        for d,r,e in zip(DAYS[m],t.split('\n'),ems):
            a=[nb(x) for x in r.split('|')]+[''];T=a[0].capitalize()
            for k,v in(("d'avril","d'avril"),('noël','Noël'),('gérard','Gérard')):T=T.replace(k,v)
            tot+=1;ev+=bool(a[4]);L.append((d,T,a[1],a[2],a[3],e,f'<div class=ev>{a[4]}</div>' if a[4] else '',f'Épisode {tot}','ev' if a[4] else ''))
    else:
        for x in JAN:a=[nb(y) if isinstance(y,str) else y for y in x];L.append((*a[:6],f'<div class="jb st">{a[6]}</div>','',''))
    for x in M[m]:a=[nb(y) if isinstance(y,str) else y for y in x];L.append((*a[:6],None,a[6],'k'))
    L.sort(key=lambda x:x[0]);c,l=C[m];st=f'style="--c:{c};--l:{l}"'
    S+=f'<div class=m {st}><h3>{nom}</h3>';o=f'<div {st}><div class=top><h1>{nom}</h1><p>{nb(th)}</p></div><div class=cards>'
    for d,T,g_,tip,q,e,lab,no,k in L:
        if k=='k':
            mt+=1;mts.append((mt,no,T,d,nom,e));lab=f'<div class=jb>{no}</div>';no=f'Métier {mt} sur 14';g_=re.sub(r'^Métier\u00a0: [^.]*\. ','',g_)
        dates.append(datetime.date(2027,m,d));j=J[dates[-1].weekday()]
        em={'ev':f'<em>{T}</em>','k':f'<em class=k>{T}</em>','':T}[k]
        S+=f'<div class="r{" x" if k else ""}"><b>{d}</b><span>{em}</span><i>{e}</i></div>'
        o+=f'<div class=card><div class=hd><div class=day><b>{d}</b><span>{j}</span></div><div style="flex:1">{lab}{f"<div class=no>{no}</div>" if no else ""}<h2>{T}</h2></div><div class=em>{e}</div></div><p>{g_}</p><div class=tip><b>Le bon geste</b>{tip}</div><div class=q><b>La question</b>{q}</div></div>'
    S+='</div>';pages.append(W(o+'</div></div>'))
S+='<p style="font-size:14px;line-height:1.9"><em style="font-style:normal;background:#ffd21f;border-radius:4px;padding:1px 5px;font-weight:700">Jaune</em> : évènement de 2027.<br><span class=k style="font-weight:700">Noir</span> : série des métiers.</p></div>'
Z='<div style="--c:#1b1922;--l:#f1f0f4"><div class=top><h1 style="font-size:36px">Gérard essaie tous les métiers</h1><p>14 vidéos, une par mois, trois en janvier</p></div><div class=cards>'+''.join(f'<div class=card style="padding:12px 14px;margin-bottom:9px;display:flex;gap:12px;align-items:center"><div class=day style="width:44px;padding:7px 0"><b style="font-size:20px">{n}</b></div><div style="flex:1"><b style="font:900 15.5px/1.2 M">{a}</b><div style="font-size:13.5px">{T}<br><span class=no>{d}{"er" if d==1 else ""} {mo.lower()}</span></div></div><div class=em style="font-size:30px">{e}</div></div>' for n,a,T,d,mo,e in mts)+'</div></div>'
pg+=[W(S),W(Z)]+pages
assert (tot,ev,mt,len(dates))==(55,13,14,73),(tot,ev,mt,len(dates))
assert len(set(dates))==73;print('écarts en jours',sorted({(b-a).days for a,b in zip(dates,dates[1:])}))
json.dump(pg,open('pages.json','w'))
