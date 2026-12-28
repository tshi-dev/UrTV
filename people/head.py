"""one head for everybody: neutral, looking straight ahead, left and right the same. Units: 1 = 10 cm. x = the person's left, y = up, z = forward.
The quad cage and its shapes are the CC0 MakeHuman base; proportions are fitted to averages.json, then softly stylised here."""
import numpy as np,json,os
D=os.path.dirname(os.path.abspath(__file__)); z=np.load(D+"/base.npz"); V0=z["V"].astype(float); F=z["F"].astype(int); G=z["G"].astype(str); TN={str(n):i for i,n in enumerate(z["tn"])}; TO=z["to"]; TI=z["ti"].astype(int); TD=z["td"].astype(float)
def vs(*g): u=np.unique(F[np.isin(G,g)]); return u[u>=0]
BODY=vs("body"); EYE=vs("helper-l-eye"); EYER=vs("helper-r-eye"); TEETH=vs("helper-upper-teeth","helper-lower-teeth"); TONGUE=vs("helper-tongue")
OC,IC,AL,MC,SN,NA,TIP,GN,ST=2886,2925,3169,3253,343,136,2109,2280,520
def _mirror():
    M=np.arange(len(V0)); 
    def near(A,B):
        for i in range(0,len(A),500): d=((V0[A[i:i+500]]*[-1,1,1])[:,None]-V0[B][None]); M[A[i:i+500]]=B[np.argmin((d**2).sum(2),1)]
    near(BODY,BODY); near(EYE,EYER); near(EYER,EYE); near(TEETH,TEETH); near(TONGUE,TONGUE); return M
MIR=_mirror(); sym=lambda V:(V+V[MIR]*[-1,1,1])/2
def add(V,n,w):
    """n may start its last part with ~ : both sides"""
    if abs(w)<1e-6: return
    if w<0 and n.endswith("-incr"): n=n[:-5]+"-decr"; w=-w
    elif w<0:
        for a,b in(("-up","-down"),("-out","-in"),("-forward","-backward"),("-convex","-concave")):
            if n.endswith(a): n=n[:-len(a)]+b; w=-w; break
    for m in ([n.replace("~","l-"),n.replace("~","r-")] if "~" in n else [n.replace("@","left"),n.replace("@","right")] if "@" in n else [n]):
        j=TN[m]; s=slice(TO[j],TO[j+1]); V[TI[s]]+=w*TD[s]
RACE=dict(caucasian=.74,african=.16,asian=.10)
def macro(V,age,male,weight):
    """age: 0 child, 1 young, 2 old"""
    A={"child":max(0,1-age),"young":1-abs(1-age),"old":max(0,age-1)}
    for a,wa in A.items():
        for g,wg in (("male",male),("female",1-male)):
            for r,wr in RACE.items(): add(V,f"macro/{r}-{g}-{a}",wa*wg*wr)
            if weight: add(V,f"macro/universal-{g}-{a}-averagemuscle-{'max' if weight>0 else 'min'}weight",wa*wg*abs(weight))
FIT=[("nose/nose-scale-horiz-incr",AL,0),("mouth/mouth-scale-horiz-incr",MC,0),("eyes/~eye-trans-out",IC,0),("eyes/~eye-scale-incr",OC,0)]
def measure(V): return dict(eye_outer_width=200*V[OC,0],eye_inner_width=200*V[IC,0],nose_width=200*V[AL,0],mouth_width=200*V[MC,0],nasion_to_subnasale=100*(V[NA,1]-V[SN,1]),subnasale_to_chin=100*(V[SN,1]-V[GN,1]))
def smooth(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
def shape(p):
    V=V0.copy(); macro(V,p.get("age",1.),p.get("male",1.),p.get("weight",0)); 
    for n,w in p.get("face",{}).items(): add(V,n,w)
    V=sym(V); goal=p.get("goal")
    if goal: # pull the measured widths to the goal, a few rounds: each shape moves its own point
        for _ in range(6):
            for n,key in (("eyes/~eye-trans-out","eye_inner_width"),("eyes/~eye-scale-incr","eye_outer_width"),("nose/nose-scale-horiz-incr","nose_width"),("mouth/mouth-scale-horiz-incr","mouth_width"),("nose/nose-scale-vert-incr","nasion_to_subnasale"),("chin/chin-height-incr","subnasale_to_chin")):
                if key not in goal: continue
                m=measure(V)[key]; U=V.copy(); add(U,n,.1); g=(measure(sym(U))[key]-m)/.1
                if abs(g)>1e-3: add(V,n,float(np.clip((goal[key]-m)/g,-.5,.5))); V=sym(V)
    return V
EXPR=dict(calm={},
 smile={"expr/mouth-corner-puller":.62,"expr/eye-@-slit":.22,"expr/mouth-part-later":.0},
 laugh={"expr/mouth-corner-puller":.85,"expr/mouth-open":.42,"expr/mouth-parling":.35,"expr/eye-@-slit":.5,"expr/eyebrows-@-up":.3},
 win={"expr/mouth-corner-puller":.75,"expr/mouth-open":.25,"expr/mouth-parling":.3,"expr/eyebrows-@-up":.75,"expr/eye-@-opened-up":.5},
 lose={"expr/mouth-depression":.55,"expr/eyebrows-@-inner-up":.85,"expr/eye-@-closure":.22,"expr/mouth-compression":.2})
def warp(P,p,ce):
    """softly stylised: larger eyes, a slightly larger head on the shoulders. ce: centre of the left eye before the warp"""
    P=P.copy(); s=p.get("eye",1.22); d0=np.zeros_like(P)
    for sx in (1,-1):
        c=ce*[sx,1,1]; r=np.linalg.norm((P-c)*[1,1.05,.8],axis=1); d0+=(P-c)*(s-1)*(1-smooth(.19,.52,r))[:,None]
    P=P+d0; k=p.get("headsize",1.10); w=smooth(6.3,7.5,P[:,1])*(k-1); o=np.array([0,7.0,.6]); return P+(P-o)*w[:,None]
def build(p,exprs=("calm",)):
    """dict name -> vertices (stylised), plus the eyes: centre and radius"""
    N=shape(p); ce=N[EYE].mean(0); ce[2]=N[EYE][:,2].min()+.5*np.ptp(N[EYE][:,1]); r=.5*np.ptp(N[EYE][:,1]); O={}
    for e in exprs:
        U=N.copy(); 
        for n,w in EXPR[e].items(): add(U,n,w)
        O[e]=warp(sym(U),p,ce)
    c2=warp(ce[None],p,ce)[0]; return O,dict(c=c2,r=r*p.get("eye",1.22)*(1+(p.get("headsize",1.1)-1)*smooth(6.3,7.5,ce[1]))),N
STUDY=dict(eye_inner_width=30.3,eye_outer_width=96.0,nasion_to_subnasale=54.1,subnasale_to_chin=65.0) # KAU, Jeddah 2015: 168 Saudi adults, mean values
MAN=dict(age=1.,male=1.,weight=-.1,goal=dict(STUDY,nose_width=36.9,mouth_width=53.),face={"nose/nose-hump-incr":.25,"chin/chin-prominent-incr":.2})
if __name__=="__main__":
    O,e,N=build(MAN,EXPR); print({k:round(float(v),1) for k,v in measure(N).items()}); print(e); print({k:v.shape for k,v in O.items()}); C=O["calm"]; print("left against right, largest difference:",np.abs(C-C[MIR]*[-1,1,1]).max()); print("max mirror gap",np.abs(V0[BODY]-V0[MIR][BODY]*[-1,1,1]).max())
