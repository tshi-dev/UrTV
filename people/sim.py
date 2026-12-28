"""putting the cloth on as a person does, with Blender's own cloth solver. Works in metres while simulating (1 unit here = 10 cm).
A stage = some seconds in which 'hands' hold chosen points and move them; between stages the hands may let go."""
from bl import *; import time
U=.1
def grid(nx,ny,h):
    idx=np.arange((nx+1)*(ny+1)).reshape(nx+1,ny+1); F=np.stack([idx[:-1,:-1],idx[1:,:-1],idx[1:,1:],idx[:-1,1:]],-1).reshape(-1,4); a,b=np.meshgrid(np.arange(nx+1)*h,np.arange(ny+1)*h,indexing="ij"); return np.stack([a.ravel(),b.ravel()],1),F
def triangle(side,h):
    """the square folded on its diagonal. a = along the fold, from its middle; b = away from the fold. Threads run at 45 degrees to the fold, as in the real cloth"""
    n=int(round(side/h)); h=side/n; q=2**-.5; idx=-np.ones((n+1,n+1),int); UV=[]
    for i in range(n+1):
        for j in range(n+1-i): idx[i,j]=len(UV); UV.append((i*h,j*h))
    F=[]
    for i in range(n):
        for j in range(n-i): F.append((idx[i,j],idx[i+1,j],idx[i+1,j+1],idx[i,j+1]) if i+j<n-1 else (idx[i,j],idx[i+1,j],idx[i,j+1],-1))
    UV=np.array(UV); return UV,np.array(F),(UV[:,0]-UV[:,1])*q,side*q-(UV[:,0]+UV[:,1])*q
class Cloth:
    def __init__(s,X,F,flat,kind="cotton"):
        s.X=X.astype(float); s.F=F; s.flat=flat; s.kind=kind; s.col=[]; s.log=[]
    def collider(s,V,F,thick=.028,fric=12.,keys=None):
        s.col.append(dict(V=V,F=F,thick=thick,fric=fric,keys=keys))
    def stage(s,name,frames,hands=(),quality=10,gravity=1.,selfc=True,damp=1.,moves=None,bend=None):
        """hands: list of (point numbers, function t(0..1) -> places). keys of colliders move during this stage only if named in moves"""
        t0=time.time(); sc=bpy.context.scene; L=bpy.data.collections.new("sim_"+name); sc.collection.children.link(L); sc.render.fps=24; sc.use_gravity=True; sc.gravity=(0,0,-9.81*gravity); sc.frame_start=1; sc.frame_end=frames
        for c in s.col:
            me=bpy.data.meshes.new("c"); me.from_pydata((B(c["V"])*U).tolist(),[],[[int(i) for i in f if i>=0] for f in c["F"]]); o=bpy.data.objects.new("collider",me); L.objects.link(o)
            if moves and c["keys"] is not None:
                o.shape_key_add(name="end"); k=o.shape_key_add(name="start"); k.data.foreach_set("co",(B(c["keys"])*U).astype("f4").ravel())
                k.value=1; k.keyframe_insert("value",frame=1); k.value=0; k.keyframe_insert("value",frame=int(frames*moves))
            o.modifiers.new("Collision","COLLISION"); k=o.collision; k.thickness_outer=max(.001,c["thick"]*U); k.thickness_inner=.02; k.cloth_friction=c["fric"]; k.damping=.6; k.use_culling=False
        me=bpy.data.meshes.new("cl"); me.from_pydata((B(s.X)*U).tolist(),[],[[int(i) for i in f if i>=0] for f in s.F]); o=bpy.data.objects.new("cl",me); L.objects.link(o); o.shape_key_add(name="now"); fl=o.shape_key_add(name="flat"); fl.data.foreach_set("co",(B(s.flat)*U).astype("f4").ravel()); fl.value=0
        w=o.vertex_groups.new(name="pin"); K=9; T=np.linspace(0,1,K); allp=[]
        for ids,fn in hands: w.add([int(i) for i in ids],1.,"REPLACE")
        if hands:
            for n,t in enumerate(T):
                Y=s.X.copy(); 
                for ids,fn in hands: Y[ids]=fn(t)
                k=o.shape_key_add(name="h%d"%n); k.data.foreach_set("co",(B(Y)*U).astype("f4").ravel())
                for m,tt in enumerate(T): k.value=float(m==n); k.keyframe_insert("value",frame=1+tt*(frames-1))
        ad=o.data.shape_keys.animation_data
        for ob in L.objects:
            sk=getattr(ob.data,"shape_keys",None)
            if sk and sk.animation_data and sk.animation_data.action:
                act=sk.animation_data.action; cur=getattr(act,"fcurves",None)
                if cur is None: cur=[c for l in act.layers for st in l.strips for b in st.channelbags for c in b.fcurves]
                for c in cur:
                    for p in c.keyframe_points: p.interpolation="LINEAR"
        md=o.modifiers.new("Cloth","CLOTH"); q=md.settings; q.quality=quality; q.bending_model="ANGULAR"
        P=dict(cotton=(.20,20,20,8,bend or .15),crepe=(.12,14,14,4,bend or .05))[s.kind]; q.mass,q.tension_stiffness,q.compression_stiffness,q.shear_stiffness,q.bending_stiffness=P; q.tension_damping=q.compression_damping=6; q.shear_damping=4; q.bending_damping=.5; q.air_damping=damp
        q.rest_shape_key=o.data.shape_keys.key_blocks["flat"]
        if hands: q.vertex_group_mass="pin"; q.pin_stiffness=1.
        c=md.collision_settings; c.use_collision=True; c.collision_quality=4; c.distance_min=.0015; c.use_self_collision=selfc; c.self_distance_min=.0028; c.self_friction=6; c.self_impulse_clamp=.4; c.impulse_clamp=.6; md.point_cache.frame_start=1; md.point_cache.frame_end=frames
        dg=bpy.context.evaluated_depsgraph_get()
        for f in range(1,frames+1):
            sc.frame_set(f)
            if f%20==0 or f==frames:
                e=o.evaluated_get(bpy.context.evaluated_depsgraph_get()).data; W=np.zeros(len(e.vertices)*3,"f4"); e.vertices.foreach_get("co",W); W=H(W.reshape(-1,3).astype(float))/U; print("sim",name,f,round(time.time()-t0,1),"s",W.min(0).round(1),W.max(0).round(1),flush=True)
        s.X=W; bad=~np.isfinite(W).all(1); print("stage",name,"bad",bad.sum(),flush=True)
        for ob in list(L.objects): bpy.data.objects.remove(ob)
        bpy.data.collections.remove(L); sc.frame_set(1); return s
def path(P0,pts,rigid=True):
    """moves a held patch along places: the patch keeps its form, its middle follows. pts are places of the middle"""
    c=P0.mean(0); K=np.array([c]+[np.array(p,float) for p in pts])
    def fn(t):
        x=t*(len(K)-1); i=min(int(x),len(K)-2); r=x-i; r=r*r*(3-2*r); return P0+(K[i]*(1-r)+K[i+1]*r-c)
    return fn
def blend(P0,mid,end):
    """each held point goes its own way: over mid to end"""
    def fn(t):
        a=2*t if t<.5 else 2*t-1; a=a*a*(3-2*a); return P0*(1-a)+mid*a if t<.5 else mid*(1-a)+end*a
    return fn
hold=lambda P0:(lambda t:P0)
