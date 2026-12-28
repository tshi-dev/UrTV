"""head cloth by simulation: a square folded into a triangle is laid on the head, falls, the agal presses it, it settles.
Axes of head.py while simulating (y up)."""
from bl import *; import time; from mathutils.bvhtree import BVHTree
class Field:
    """distance to the body on a grid; closed solid made by voxel remesh so that no hole can leak"""
    def __init__(s,parts,lo=(-3.4,3.2,-2.6),hi=(3.4,11.2,3.6),h=.085,vox=.055):
        import bmesh; b=bmesh.new()
        for v,f in parts: # every part is closed first: an open shell lets the cloth slip inside
            t=bmesh.new(); vs=[t.verts.new(x) for x in v.tolist()]; [t.faces.new([vs[int(i)] for i in q if i>=0]) for q in f]; bmesh.ops.holes_fill(t,edges=[e for e in t.edges if e.is_boundary],sides=0); bmesh.ops.triangulate(t,faces=[q for q in t.faces if len(q.verts)>4]); bmesh.ops.recalc_face_normals(t,faces=t.faces[:]); me=bpy.data.meshes.new("t"); t.to_mesh(me); t.free(); b.from_mesh(me)
        me=bpy.data.meshes.new("solid"); b.to_mesh(me); b.free(); o=bpy.data.objects.new("solid",me); bpy.context.scene.collection.objects.link(o); m=o.modifiers.new("r","REMESH"); m.mode="VOXEL"; m.voxel_size=vox; bpy.context.view_layer.update(); e=o.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh()
        W=np.zeros(len(e.vertices)*3,"f4"); e.vertices.foreach_get("co",W); W=H(W.reshape(-1,3).astype(float)); P=[tuple(p.vertices) for p in e.polygons]; T=BVHTree.FromPolygons(W.tolist(),P); bpy.data.objects.remove(o)
        s.lo=np.array(lo); s.h=h; s.n=((np.array(hi)-s.lo)/h).astype(int)+1; D=np.zeros(s.n)
        for i in range(s.n[0]):
            for j in range(s.n[1]):
                for k in range(s.n[2]):
                    p=mathutils.Vector((lo[0]+i*h,lo[1]+j*h,lo[2]+k*h)); q,nn,_,d=T.find_nearest(p); D[i,j,k]=d if (p-q).dot(nn)>0 else -d
        s.D=D; print('solid: inside the head',s(np.array([[0,8.,.3],[0,6.6,.2],[.5,7.4,.9]])).round(2))
    def __call__(s,P,grad=False):
        q=np.clip((P-s.lo)/s.h,0,s.n-1.001); i=q.astype(int); f=q-i; D=s.D; c=lambda a,b,c_:D[i[:,0]+a,i[:,1]+b,i[:,2]+c_]; x,y,z=f.T
        c00=c(0,0,0)*(1-x)+c(1,0,0)*x; c01=c(0,0,1)*(1-x)+c(1,0,1)*x; c10=c(0,1,0)*(1-x)+c(1,1,0)*x; c11=c(0,1,1)*(1-x)+c(1,1,1)*x; d=(c00*(1-y)+c10*y)*(1-z)+(c01*(1-y)+c11*y)*z
        if not grad: return d
        e=s.h*.6; g=np.stack([s(P+np.eye(3)[a]*e)-s(P-np.eye(3)[a]*e) for a in range(3)],1); return d,g/(np.linalg.norm(g,axis=1)[:,None]+1e-9)
def sheet(side,n,front,top,wob,rng,cz):
    """right-angled triangle; its long edge lies in front. u,v run along the threads"""
    h=side/n; q=2**-.5; idx=-np.ones((n+1,n+1),int); X=[];UV=[]
    for i in range(n+1):
        for j in range(n+1-i): idx[i,j]=len(X); u,v=i*h,j*h; X.append(((u-v)*q,top,cz+front-(side*q-(u+v)*q))); UV.append((u,v))
    Fc=[]
    for i in range(n):
        for j in range(n-i): Fc.append((idx[i,j],idx[i+1,j],idx[i+1,j+1],idx[i,j+1]) if i+j<n-1 else (idx[i,j],idx[i+1,j],idx[i,j+1],-1))
    X=np.array(X); X[:,1]+=wob*np.sin(np.abs(X[:,0])*5+X[:,2]*3+rng.uniform(0,6)); return X,np.array(UV),np.array(Fc),idx
def strip(length,depth,h,front,top,wob,rng,cz):
    n1,n2=int(length/h),int(depth/h); idx=np.arange((n1+1)*(n2+1)).reshape(n1+1,n2+1); a=(np.arange(n1+1)-n1/2)*h; b=np.arange(n2+1)*h; AA,BB=np.meshgrid(a,b,indexing="ij"); X=np.stack([AA.ravel(),np.full(AA.size,top),cz+front-BB.ravel()],1); X[:,1]+=wob*np.sin(np.abs(X[:,0])*5+X[:,2]*3)
    Fc=np.stack([idx[:-1,:-1],idx[1:,:-1],idx[1:,1:],idx[:-1,1:]],-1).reshape(-1,4); return X,np.stack([AA.ravel()+length/2,BB.ravel()],1),Fc,idx
def drape(f,ring,rect=None,side=13.,n=96,front=1.78,thick=.115,steps=(260,100,520),bend=.09,shear=.30,iters=20,seed=1,hands=(),grav=5.5,fric=.45,stand=None):
    """ring: function(P)->height over the agal's plane, centre z. ends: for the left (+x) and right (-x) corner a path of places, None = falls by itself"""
    rng=np.random.default_rng(seed); q=2**-.5; hr,cz,top=ring; X,UV,Fc,idx=strip(rect[0],rect[1],rect[2],front,top+.12,.004,rng,cz) if rect else sheet(side,n,front,top+.12,.004,rng,cz); I,J=np.nonzero(idx>=0); C=[]; n1,n2=idx.shape[0]-1,idx.shape[1]-1
    def con(di,dj,key,k):
        ii,jj=I+di,J+dj; ok=(ii<=n1)&(jj<=n2)&(ii>=0)&(jj>=0); a0=idx[I[ok],J[ok]]; e=idx[ii[ok],jj[ok]]; c=key(I[ok],J[ok]); g=e>=0; a0,e,c=a0[g],e[g],c[g]
        for v in np.unique(c): m=c==v; C.append((a0[m],e[m],np.linalg.norm(X[a0[m]]-X[e[m]],axis=1),k))
    con(1,0,lambda i,j:i%2,1.); con(0,1,lambda i,j:j%2,1.); con(1,1,lambda i,j:i%2,shear); con(1,-1,lambda i,j:i%2,shear); con(2,0,lambda i,j:(i//2)%2,bend*1.5); con(0,2,lambda i,j:(j//2)%2,bend*1.5); con(4,0,lambda i,j:(i//4)%2,bend); con(0,4,lambda i,j:(j//4)%2,bend)
    A_,B_=(UV[:,0]-rect[0]/2,UV[:,1]) if rect else ((UV[:,0]-UV[:,1])*q,side*q-(UV[:,0]+UV[:,1])*q); O=X.copy(); w=np.ones(len(X)); crown=np.nonzero(np.hypot(X[:,0],X[:,2]-cz)<.30)[0]; w[crown]=0; T1=steps[0]; T2=T1+steps[1]; T3=T2+steps[2]; dt=1/60/2; G=np.array([0,-grav*10,0]); t0=time.time(); st={}; band=None
    TH=np.full(len(X),thick)+(.07*np.clip((A_-2.4)/.6,0,1) if rect else 0)
    for s in range(T3):
        vel=np.clip((X-O)*(.985 if s<T2+steps[2]*.6 else .94),-.22,.22); O=X.copy(); X=X+vel+(G*dt*dt)*(w>0)[:,None]
        if s<60: X[crown]-=[0,.12/60,0]; O[crown]=X[crown]
        for it in range(iters):
            for a,e,L,k in (C if it%2 else C[::-1]):
                if k<1 and it%3==1: continue
                d=X[e]-X[a]; l=np.linalg.norm(d,axis=1)+1e-9; W=w[a]+w[e]; g=(k*(l-L)/l/np.maximum(W,1e-9))[:,None]*d; X[a]+=g*w[a][:,None]; X[e]-=g*w[e][:,None]
            if it%3==2 or it==iters-1:
                d=f(X); m=(d<TH)&(w>0)
                if m.any(): dd,g=f(X[m],True); Y=X[m]+g*(TH[m]-dd)[:,None]; mv=Y-O[m]; tn=mv-(mv*g).sum(1)[:,None]*g; X[m]=Y-tn*fric
            if T1<=s<T2:
                if band is None: band=np.nonzero((np.abs(hr(X))<.55)&(f(X)<.9)&(X[:,1]>top-2.2))[0]
                k=min(1,(s-T1+1)/(steps[1]*.6)); Y=X[band]; m=np.abs(hr(Y))<.13; 
                if m.any(): dd,g=f(Y[m],True); X[band[m]]=Y[m]-g*(np.maximum(dd-thick-.35*(1-k),0)*.6)[:,None]
            if stand is not None and it%4==1: X=stand(X,UV,s/T3)
        if s==T2-1: m=np.abs(hr(X[band]))<.11; w[crown]=1; w[band[m]]=0; print("agal holds",m.sum())
        if s>=T2:
            u_=(s-T2)/steps[2]
            for n_,(aa,path,until,*rr) in enumerate(hands):
                if u_>until: 
                    if until>=1: pass
                    else: continue
                if n_ not in st: i0=int(np.argmin((A_-aa)**2+(B_-.1)**2)); st[n_]=(i0,np.nonzero((np.abs(A_-aa)<(rr[0] if rr else .34))&(B_<(rr[0]*1.4 if rr else .5)))[0],X[i0].copy())
                i0,N_,p0=st[n_]; K=[p0]+[np.array(v,float) for v in path]; t=min(1,u_/.55)*(len(K)-1); a=min(int(t),len(K)-2); r=t-a; r=r*r*(3-2*r); X[N_]+=(K[a]*(1-r)+K[a+1]*r-X[i0])*(1. if u_<.6 or rect else .25)
                if rect and until>=1 and u_>.56: w[N_]=0; O[N_]=X[N_]
            m=((np.abs(A_)<2.2)&(B_<1.3)) if rect else ((np.abs(A_)<1.0)&(B_<1.1)); dd,g=f(X[m],True); lim=thick+(.02 if rect else .05+.17*np.clip(1-B_[m]/.9,0,1)); X[m]-=g*(np.maximum(dd-lim,0)*(.3 if rect else .10))[:,None]
        if s%120==0: print("cloth",s,round(time.time()-t0,1),"s",X.min(0).round(1),X.max(0).round(1),flush=True)
    X=settle(X,f,C,TH,w); X=X if rect else crease(X,UV,side,f); a,e,L,k=C[0]; print("stretch %.3f"%np.abs(np.linalg.norm(X[e]-X[a],axis=1)/L-1).mean(),"deepest",f(X).min().round(3)); return X,UV,Fc
def settle(X,f,C,thick,w):
    """last: smooth away the small shakes, keep off the body"""
    for _ in range(6):
        S=np.zeros_like(X); n=np.zeros(len(X))
        for a,e,L,k in C[:4]: np.add.at(S,a,X[e]); np.add.at(S,e,X[a]); np.add.at(n,a,1); np.add.at(n,e,1)
        X=X+.35*(S/n[:,None]-X)*(n>3)[:,None]
        for _ in range(3): d,g=f(X,True); X=X+g*np.maximum(thick-d,0)[:,None]
    return X
def crease(X,UV,side,f,front_len=1.0,amp=.10,wide=.10):
    """the ironed fold that runs back from the middle of the front edge (mirzam)"""
    q=2**-.5; a=(UV[:,0]-UV[:,1])*q; b=side*q-(UV[:,0]+UV[:,1])*q; w=np.exp(-(a/wide)**2)*np.clip(1-b/front_len,0,1)**.5; d,g=f(X,True); return X+g*(amp*w)[:,None]
def shemagh_image(px=128,red="#B01E2B",white="#F4EEE6",reps=1):
    """one repeat of the weave: blocks in a chequer, tied by slanting threads"""
    y,x=(np.mgrid[0:px,0:px]+.5)/px; m=np.zeros((px,px))
    for ox,oy in((0,0),(.5,.5),(1,1),(1,0),(0,1),(-.5,.5),(.5,-.5),(1.5,.5),(.5,1.5)):
        u,v=x-ox,y-oy; m=np.maximum(m,((np.abs(u+.25*v)<.235)&(np.abs(v)<.185)))
        for k in(-1,1): m=np.maximum(m,((np.abs(v-k*.25+(u*k-.25)*0-(0))<.095)&(np.abs(u-k*.25-(v-k*.25)*.9)<.055)))
        for k in(-1,1): m=np.maximum(m,((np.abs(u-k*.27)<.045)&(np.abs(v)<.10)))
    for _ in range(2): m=(m+np.roll(m,1,0)+np.roll(m,-1,0)+np.roll(m,1,1)+np.roll(m,-1,1))/5
    c=lin(white)*(1-m[...,None])+lin(red)*m[...,None]; im=bpy.data.images.new("weave",px,px,float_buffer=True); im.colorspace_settings.name="Linear Rec.709"; im.pixels.foreach_set(np.concatenate([c,np.ones((px,px,1))],2).astype("f4").ravel()); im.pack(); return im
def clothmat(name,kind,period=.145,side=13.,col="#F3F1EC"):
    m=mat(name,col,.82,sss=.06,sheen=.25,scale=.05,radius=(1,.9,.8),spec=.2); T=m.node_tree; b=T.nodes["Principled BSDF"]; uv=T.nodes.new("ShaderNodeUVMap"); uv.uv_map="uv"; mp=T.nodes.new("ShaderNodeMapping"); T.links.new(uv.outputs[0],mp.inputs[0]); mp.inputs["Scale"].default_value=(1/period,)*3
    if kind=="plain": b.inputs["Roughness"].default_value=.7; b.inputs["Sheen Weight"].default_value=.35
    if kind=="shemagh":
        t=T.nodes.new("ShaderNodeTexImage"); t.image=shemagh_image(); T.links.new(mp.outputs[0],t.inputs[0]); mx=T.nodes.new("ShaderNodeMix"); mx.data_type="RGBA"; mx.inputs[7].default_value=(*lin("#F4EEE6"),1); T.links.new(t.outputs[0],mx.inputs[6])
        s=T.nodes.new("ShaderNodeSeparateXYZ"); T.links.new(uv.outputs[0],s.inputs[0]); mi=T.nodes.new("ShaderNodeMath"); mi.operation="MINIMUM"; T.links.new(s.outputs[0],mi.inputs[0]); T.links.new(s.outputs[1],mi.inputs[1]); lt=T.nodes.new("ShaderNodeMath"); lt.operation="LESS_THAN"; lt.inputs[1].default_value=.0; T.links.new(mi.outputs[0],lt.inputs[0]); T.links.new(lt.outputs[0],mx.inputs[0]); T.links.new(mx.outputs[2],b.inputs["Base Color"])
    n=T.nodes.new("ShaderNodeTexWave"); n.inputs["Scale"].default_value=9; n.inputs["Distortion"].default_value=.0; T.links.new(uv.outputs[0],n.inputs[0]); bp=T.nodes.new("ShaderNodeBump"); bp.inputs["Strength"].default_value=.03; bp.inputs["Distance"].default_value=.01; T.links.new(n.outputs[1],bp.inputs["Height"]); T.links.new(bp.outputs[0],b.inputs["Normal"]); return m
def cloth_object(X,UV,Fc,mt,thick=.034):
    o=mesh("cloth",B(X),Fc,mt); l=o.data.uv_layers.new(name="uv"); vi=np.zeros(len(o.data.loops),"i4"); o.data.loops.foreach_get("vertex_index",vi); l.data.foreach_set("uv",UV[vi].astype("f4").ravel())
    s=o.modifiers.new("s","SUBSURF"); s.levels=s.render_levels=2; t=o.modifiers.new("t","SOLIDIFY"); t.thickness=thick; t.offset=0; return o
