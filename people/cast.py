"""everybody comes from one head: only numbers change"""
import head as hd
F_=dict(eye_inner_width=28.8,eye_outer_width=93.0,nasion_to_subnasale=53.2,subnasale_to_chin=60.3,nose_width=32.9,mouth_width=50.) # women, same study
def who(base,**k): d={**base,**k}; d["face"]={**base.get("face",{}),**k.get("face",{})}; return d
MAN=hd.MAN; g=lambda **k:dict(MAN["goal"],**k)
SCARF=dict(kind="plain",col="#1B1A1E",front=1.48,agal_y=.80,agal_tilt=.13,visor=.10,puff=.06,depth=.14,folds=.075,ends=("wrap","near"))
WHO=dict(
 # slim oval face, straight fine nose
 young=who(MAN,age=.92,skin="tan",hair="#21160F",goal=g(nose_width=35.,mouth_width=51.,subnasale_to_chin=63.),face={"head/head-oval":.55,"nose/nose-hump-incr":.05,"nose/nose-point-width-incr":-.3,"chin/chin-width-incr":-.35,"cheek/~cheek-volume-incr":.30},beard=dict(len=.028,n=110000,tint=.68,r=.0016),cloth=dict(kind="shemagh",ends=("back","back"))),
 # broad square jaw, strong wide nose, about forty
 white=who(MAN,age=1.32,weight=.35,skin="warm",hair="#1C130E",seed=5,goal=g(nose_width=42.5,mouth_width=57.,nasion_to_subnasale=51.5,subnasale_to_chin=67.),face={"nose/nose-hump-incr":0.,"nose/nose-point-width-incr":.6,"nose/nose-volume-incr":.5,"head/head-square":.8,"chin/chin-width-incr":.8,"chin/chin-bones-incr":.5,"cheek/~cheek-volume-incr":.35},beard=dict(goatee=True,join=.10,len=.030,n=85000,tint=.60,r=.0018),brow=dict(thick=.072,arch=.015),eyecol="#4A2E18",cloth=dict(kind="ghutra",ends=("back","front"),front=1.66)),
 # long thin face, high cheek bones, hooked long nose
 grand=who(MAN,age=1.85,weight=-.25,skin="tan",hair="#D9D5CE",beardcol="#E9E6E0",seed=8,eye=1.05,lids=(1.45,1.15),flat=4,goal=g(nose_width=39.,mouth_width=52.,nasion_to_subnasale=56.5,subnasale_to_chin=66.),face={"eyes/~eye-bag-incr":-.3,"nose/nose-hump-incr":.65,"nose/nose-point-down":.6,"head/head-age-incr":.4,"head/head-rectangular":.45,"cheek/~cheek-volume-incr":-.25,"cheek/~cheek-bones-incr":.5,"head/head-fat-incr":0},beard=dict(cheek=-.03,len=.17,n=62000,tint=.30,r=.0028,lift=.35,mlen=.5,under=.14),brow=dict(thick=.072,len=.12,arch=.03),eyecol="#3A2416",cloth=dict(kind="ghutra",ends=("back","back"),front=1.64),collar_drop=.47,bisht=dict()),
 woman=who(MAN,male=0.,weight=-.05,skin="light",hair="#23160F",seed=11,goal=F_,eye=1.10,neck=.70,shoulder=.76,face={"nose/nose-hump-incr":.08,"cheek/~cheek-volume-incr":.45,"mouth/mouth-upperlip-volume-incr":.55,"mouth/mouth-lowerlip-volume-incr":.55,"head/head-oval":.4,"eyebrows/eyebrows-trans-up":.45},beard=None,lipk=1.,brow=dict(thick=.040,arch=.10,inner=.0,tail=.15,n=2200,len=.065,up=1.30),lids=(1.72,1.22),lidshade=.12,lash=dict(n=130,len=.034,r=.0017),robe="#17161A",plain_robe=True,cloth=SCARF))
WHO["rose"]=who(WHO["woman"],cloth=dict(SCARF,col="#A98A8E"))

WHO["man3"]=who(WHO["young"],cloth=None,wear=dict(what="shemagh"),steps=True); WHO["wom3"]=who(WHO["woman"],cloth=None,wear=dict(what="hijab",col="#1B1A1E"),steps=True)
