"""everybody comes from one head: only numbers change"""
import head as hd
F_=dict(eye_inner_width=30.3,eye_outer_width=95.1,nasion_to_subnasale=53.2,subnasale_to_chin=60.3,nose_width=32.9,mouth_width=50.) # women, same study
def who(base,**k): d={**base,**k}; d["face"]={**base.get("face",{}),**k.get("face",{})}; return d
MAN=hd.MAN
WHO=dict(
 young=who(MAN,skin="tan",hair="#21160F",beard=dict(cheek=-.07,len=.04,n=62000,tint=.42,r=.0023),cloth=dict(kind="shemagh",ends=("back","front"))),
 white=who(MAN,age=1.25,weight=.25,skin="warm",hair="#1C130E",seed=5,goal=dict(MAN["goal"],nose_width=38.5,mouth_width=55.,subnasale_to_chin=67.),face={"nose/nose-hump-incr":.1,"head/head-square":.45,"cheek/~cheek-volume-incr":.25,"chin/chin-width-incr":.35,"eyebrows/eyebrows-angle-down":.2},beard=dict(sides=0.,cheek=0,len=.045,n=30000,tint=.42,r=.0024),brow=dict(thick=.07,arch=.03),cloth=dict(kind="ghutra",ends=("back","back"),front=1.72)),
 grand=who(MAN,age=1.78,weight=-.1,skin="tan",hair="#D9D5CE",beardcol="#E9E6E0",seed=8,eye=1.10,lids=(1.75,1.4),goal=dict(MAN["goal"],nose_width=39.5,mouth_width=54.),face={"nose/nose-hump-incr":.55,"nose/nose-point-down":.3,"head/head-age-incr":.35,"cheek/~cheek-volume-incr":.1,"head/head-fat-incr":0},beard=dict(cheek=-.02,len=.17,n=62000,tint=.30,r=.0030,lift=.35),brow=dict(thick=.075,len=.12,arch=.03),eyecol="#3A2416",cloth=dict(kind="ghutra",ends=("front","front"),front=1.72),bisht=dict()),
 woman=who(MAN,male=0.,weight=-.05,skin="light",hair="#23160F",seed=11,goal=F_,eye=1.24,neck=.70,shoulder=.76,face={"nose/nose-hump-incr":.08,"cheek/~cheek-volume-incr":.5,"mouth/mouth-upperlip-volume-incr":.55,"mouth/mouth-lowerlip-volume-incr":.55,"head/head-oval":.4,"eyebrows/eyebrows-trans-up":.45},beard=None,lipk=1.,brow=dict(thick=.042,arch=.075,n=1700,len=.07,up=1.32),lash=dict(n=150,len=.075,r=.0030),robe="#17161A",plain_robe=True,cloth=dict(kind="plain",col="#1B1A1E",rect=(19.,7.,.135),front=1.55,ends=("scarf","scarf"),thick=.10,bend=.05)))
