import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from bl import *; import head as hd,json
VIEWS=dict(front=(0,2),tq=(38,3),side=(90,2),back=(180,4),below=(0,-32),tq2=(-38,3))
def clay(p,exprs,views,res=520,samples=32):
    O,e,N=hd.build(p,exprs); g=mat("clay","#B9B2A8",.55); w=mat("white","#E8E4DC",.25); dark=mat("dark","#4A4641",.3); fb=hd.F[hd.G=="body"]; ft=hd.F[np.isin(hd.G,("helper-upper-teeth","helper-lower-teeth"))]
    for x in exprs:
        for v in views:
            for o in list(bpy.data.objects): bpy.data.objects.remove(o)
            scene(res,1.12,samples); V=B(O[x]); W,Q=subdiv(V,fb,2); mesh("head",W,Q,g); mesh("teeth",V,ft,w)
            for s in(1,-1): ball("eye",e["c"]*[s,1,1],e["r"],w)
            cam(*VIEWS[v]); shot(f"clay_{x}_{v}")
clear(); job=json.loads(os.environ.get("JOB") or sys.argv[-1]); k=job.pop("do"); globals()[k](**{"p":hd.MAN,**job}) if k=="clay" else __import__(k).run(**job)
