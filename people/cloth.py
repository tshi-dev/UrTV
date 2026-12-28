"""head cloth by simulation: a square folded into a triangle is laid on the head, falls, the agal presses it, it settles.
Axes of head.py while simulating (y up)."""
from bl import *; import time; from mathutils.bvhtree import BVHTree
class Field:
    """distance to the body on a grid; closed solid made by voxel remesh so that no hole can leak"""
    def __init__(s,parts,lo=(-4.25,3.2,-3.4),hi=(4.25,11.2,3.6),h=.085,vox=.055):
        import bmesh; b=bmesh.new()
        for v,f in parts: # every part is closed first: an open shell lets the cloth slip inside
            t=bmesh.new(); vs=[t.verts.new(x) for x in v.tolist()]; [t.faces.new([vs[int(i)] for i in q if i>=0]) for q in f]; bmesh.ops.holes_fill(t,edges=[e for e in t.edges if e.is_boundary],sides=0); bmesh.ops.triangulate(t,faces=[q for q in t.faces if len(q.verts)>4]); bmesh.ops.recalc_face_normals(t,faces=t.faces[:]); me=bpy.data.meshes.new("t"); t.to_mesh(me); t.free(); b.from_mesh(me)
        me=bpy.data.meshes.new("solid"); b.to_mesh(me); b.free(); o=bpy.data.objects.new("solid",me); bpy.context.scene.collection.objects.link(o); m=o.modifiers.new("r","REMESH"); m.mode="VOXEL"; m.voxel_size=vox; bpy.context.view_layer.update(); e=o.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh()
        W=np.zeros(len(e.vertices)*3,"f4"); e.vertices.foreach_get("co",W); W=H(W.reshape(-1,3).astype(float)); P=[tuple(p.vertices) for p in e.polygons]; s.mesh=(W,np.array([p if len(p)==4 else p+(-1,) for p in P])); T=BVHTree.FromPolygons(W.tolist(),P); bpy.data.objects.remove(o)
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
def links(idx,X,bend,shear):
    """threads that keep their length, diagonals that may give a little, long ones against sharp bends"""
    I,J=np.nonzero(idx>=0); C=[]; n1,n2=idx.shape[0]-1,idx.shape[1]-1
    for di,dj,key,k in ((1,0,lambda i,j:i%2,1.),(0,1,lambda i,j:j%2,1.),(1,1,lambda i,j:i%2,shear),(1,-1,lambda i,j:i%2,shear),(2,0,lambda i,j:(i//2)%2,bend),(0,2,lambda i,j:(j//2)%2,bend)):
        ii,jj=I+di,J+dj; ok=(ii<=n1)&(jj<=n2)&(ii>=0)&(jj>=0); a0=idx[I[ok],J[ok]]; e=idx[ii[ok],jj[ok]]; c=key(I[ok],J[ok]); g=e>=0; a0,e,c=a0[g],e[g],c[g]
        for v in np.unique(c): m=c==v; C.append((a0[m],e[m],np.linalg.norm(X[a0[m]]-X[e[m]],axis=1),k))
    return C
def fall(f,ring,thick,puff=.30,visor=.55,ds=.04,length=10.,na=144):
    """the way down from the crown for every direction round the head: over the cap, under the agal, then straight down until it meets the shoulder and lies on it"""
    hr,cz,top=ring; a=np.arange(na)*2*math.pi/na; e=np.stack([np.sin(a),0*a,np.cos(a)],1); up=np.array([0,1.,0]); p=np.tile([0,top+thick,cz],(na,1))+e*1e-3; past=np.zeros(na); K=int(length/ds); R=np.zeros((na,K+1,3)); R[:,0]=p; S0=np.zeros(na); fr=np.exp(-(np.angle(np.exp(1j*a))/.62)**2)
    plane=lambda v:(v*e).sum(1)[:,None]*e+v[:,1:2]*up
    for k in range(K):
        d,g=f(p,True); g=plane(g); g/=np.linalg.norm(g,axis=1)[:,None]+1e-9; free=hr(p)<-.10; past+=ds*free; S0+=ds*~free; o=(puff+(visor-puff)*fr)*np.exp(-(past/(.30+.35*fr))**2)
        t=np.where(free[:,None],-up+e*o[:,None],e-(e*g).sum(1)[:,None]*g-.02*up); touch=d<thick+.02; into=np.minimum((t*g).sum(1),0)*touch; t=t-into[:,None]*g; t+=e*.12*(np.linalg.norm(t,axis=1)<.35)[:,None]; t/=np.linalg.norm(t,axis=1)[:,None]+1e-9; t[:,1]=np.minimum(t[:,1],.05); p=p+t*ds
        d,g=f(p,True); g=plane(g); p=p+g*(np.where(free,np.maximum(thick-d,0),thick-d)*np.where(p[:,1]>3.4,1,0))[:,None]; R[:,k+1]=p
    ker=np.array([1,2,3,2,1.])/9
    for _ in range(3): R=sum(w*np.roll(R,s,0) for w,s in zip(ker,range(-2,3)))
    print("fall: crown to agal %.2f..%.2f"%(S0.min(),S0.max()),"x at cheek",R[na//4,int(3.2/ds)].round(2)); return a,ds,R
step=lambda a,b,x:(lambda t:t*t*(3-2*t))(np.clip((x-a)/(b-a),0,1))
def edge(X,idx,A_,B_,f,TH,sg=3.2):
    """the front edge: one calm line over the forehead, the same left and right"""
    n=idx.shape[0]-1; k=np.exp(-.5*(np.arange(-10,11)/sg)**2); k/=k.sum(); Y=X.copy(); G=lambda Z:np.stack([np.convolve(np.pad(Z[:,a],10,"edge"),k,"valid") for a in range(3)],1)
    for c in range(0,14):
        r=np.array([idx[i,n-c-i] for i in range(n-c+1)]); Z=X[r]; M=(Z+Z[::-1]*[-1,1,1])/2; S=G(M); S=S+G(M-S); w=np.exp(-(B_[r]/.9)**2)*(1-step(2.1,3.2,np.abs(A_[r]))); Y[r]=Z+(S-Z)*w[:,None]
    for _ in range(4): d,g=f(Y,True); Y=Y+g*np.maximum(TH-d,0)[:,None]
    return Y
def hang(f,ring,side=13.,n=104,front=1.66,thick=.115,pleats=17,depth=.24,steps=300,bend=.03,shear=.25,iters=22,grav=5.5,fric=.5,seed=1,ends=(None,None),soft=.11,puff=.34,visor=.34,folds=.125):
    """lays the folded square along those ways, gathers what is too much into pleats, then lets it fall and rest"""
    rng=np.random.default_rng(seed); q=2**-.5; hr,cz,top=ring; X0,UV,Fc,idx=sheet(side,n,front,top+.12,0,rng,cz); C=links(idx,X0,bend,shear); A_=(UV[:,0]-UV[:,1])*q; B_=side*q-(UV[:,0]+UV[:,1])*q; r=np.hypot(A_,front-B_); ph=np.arctan2(A_,front-B_)
    a,ds,R=fall(f,ring,thick,puff,visor); na=len(a); u=(ph%(2*math.pi))/(2*math.pi)*na; i=u.astype(int)%na; t=(u-u.astype(int))[:,None]; s=np.clip(r/ds,0,R.shape[1]-1.01); j=s.astype(int); w=(s-j)[:,None]; at=lambda ii:R[ii,j]*(1-w)+R[ii,j+1]*w; X=at(i)*(1-t)+at((i+1)%na)*t
    e=np.stack([np.sin(ph),0*ph,np.cos(ph)],1); rad=np.maximum(np.hypot(X[:,0],X[:,2]-cz),.2); lam=np.maximum(r/rad,1); k=pleats/rad; Am=np.minimum(np.minimum(np.sqrt(2*(lam**2-1)),lam*1.57)/k,depth)*np.clip((-hr(X)-.12)/1.1,0,1)*step(.75,1.25,np.abs(ph)); wv=np.cos(pleats*ph+.9*np.sin(3*np.abs(ph))+.5*np.sin(np.abs(ph)*7+rng.uniform(0,6))); X=X+e*(Am*(1+wv))[:,None]
    band=(np.abs(hr(X))<.12)&(X[:,1]>top-2.4)&(f(X)<.35); w=np.where(band,0.,1.); TH=thick-.040*np.exp(-(hr(X)/.17)**2); d,g=f(X,True); X=X-g*(np.maximum(d-TH,0)*band)[:,None]; O=X.copy(); dt=1/120; G=np.array([0,-grav*10,0]); t0=time.time(); print("agal holds",band.sum(),"gather",lam.max().round(2)); st=[]
    for sg,path in zip((1,-1),ends):
        if path: c=int(np.argmin((A_-sg*path[0])**2+B_**2)); st.append((np.nonzero((np.abs(A_-sg*path[0])<.5)&(B_<.7))[0],c,[X[c].copy()]+[np.array(v)*[sg,1,1] for v in path[1]],len(path)>2))
    for s in range(steps):
        vel=np.clip((X-O)*(.985 if s<steps*.6 else .93),-.16,.16); O=X.copy(); X=X+(vel+G*dt*dt*min(1,s/40+.2))*(w>0)[:,None]
        for N_,c,K,keep in st:
            h=min(1,s/(steps*.55))*(len(K)-1); z=min(int(h),len(K)-2); y=h-z; y=y*y*(3-2*y); X[N_]+=(K[z]*(1-y)+K[z+1]*y-X[c])*(1. if s<steps*.62 or keep else 0)
        for it in range(iters):
            for a_,e_,L,k_ in (C if it%2 else C[::-1]):
                if k_<1 and it%3==1: continue
                d=X[e_]-X[a_]; l=np.linalg.norm(d,axis=1)+1e-9; W=w[a_]+w[e_]; g=(k_*np.where(l<L,soft,1.)*(l-L)/l/np.maximum(W,1e-9))[:,None]*d; X[a_]+=g*w[a_][:,None]; X[e_]-=g*w[e_][:,None]
            if it%3==2 or it==iters-1:
                d=f(X); m=(d<TH)&(w>0)
                if m.any(): dd,g=f(X[m],True); Y=X[m]+g*(TH[m]-dd)[:,None]; mv=Y-O[m]; tn=mv-(mv*g).sum(1)[:,None]*g; X[m]=Y-tn*fric
        if s%100==0: print("cloth",s,round(time.time()-t0,1),"s",X.min(0).round(1),X.max(0).round(1),flush=True)
    X=settle(X,f,C,TH,w); X=edge(X,idx,A_,B_,f,TH); X=X+(crease(X,UV,side,f)-X)*step(.13,.42,-hr(X))[:,None]
    d,g=f(X,True); ap=np.abs(ph); z_=11*ap+.8*np.sin(5*ap+.7)+.5*np.sin(9*ap+2); X=X+g*(folds*(np.abs(np.sin(z_))**.8-.15)*step(.15,1.3,-hr(X))*step(.98,1.35,ap)*(.7+.3*np.sin(3*ap+ph)))[:,None]; a_,e_,L,_=C[0]; print("stretch %.3f"%np.abs(np.linalg.norm(X[e_]-X[a_],axis=1)/L-1).mean(),"deepest",f(X).min().round(3)); return X,UV,Fc
def settle(X,f,C,thick,w):
    """last: smooth away the small shakes, keep off the body"""
    for _ in range(3):
        S=np.zeros_like(X); n=np.zeros(len(X))
        for a,e,L,k in C[:4]: np.add.at(S,a,X[e]); np.add.at(S,e,X[a]); np.add.at(n,a,1); np.add.at(n,e,1)
        X=X+.35*(S/n[:,None]-X)*(n>3)[:,None]
        for _ in range(3): d,g=f(X,True); X=X+g*np.maximum(thick-d,0)[:,None]
    return X
def crease(X,UV,side,f,front_len=1.0,amp=.085,wide=.17):
    """the ironed fold that runs back from the middle of the front edge (mirzam)"""
    q=2**-.5; a=(UV[:,0]-UV[:,1])*q; b=side*q-(UV[:,0]+UV[:,1])*q; w=np.exp(-(a/wide)**2)*np.clip(1-b/front_len,0,1)**.5; d,g=f(X,True); return X+g*(amp*w)[:,None]+np.array([0,1.,0])*(.13*np.exp(-(np.abs(a)/.26)**1.5)*np.exp(-(b/.45)**2))[:,None]
def shemagh_image(px=128,red="#B23A44",white="#F1E6DF",reps=1):
    """one repeat of the weave: blocks in a chequer, tied by slanting threads"""
    y,x=(np.mgrid[0:px,0:px]+.5)/px; m=np.zeros((px,px))
    for ox,oy in((0,0),(.5,.5),(1,1),(1,0),(0,1),(-.5,.5),(.5,-.5),(1.5,.5),(.5,1.5)):
        u,v=x-ox,y-oy; m=np.maximum(m,((np.abs(u+.25*v)<.235)&(np.abs(v)<.185)))
        for k in(-1,1): m=np.maximum(m,((np.abs(v-k*.25+(u*k-.25)*0-(0))<.095)&(np.abs(u-k*.25-(v-k*.25)*.9)<.055)))
        for k in(-1,1): m=np.maximum(m,((np.abs(u-k*.27)<.045)&(np.abs(v)<.10)))
    for _ in range(2): m=(m+np.roll(m,1,0)+np.roll(m,-1,0)+np.roll(m,1,1)+np.roll(m,-1,1))/5
    c=lin(white)*(1-m[...,None])+lin(red)*m[...,None]; im=bpy.data.images.new("weave",px,px,float_buffer=True); im.colorspace_settings.name="Linear Rec.709"; im.pixels.foreach_set(np.concatenate([c,np.ones((px,px,1))],2).astype("f4").ravel()); im.pack(); return im
def square_image(side,period,px=30,red="#A92C38",white="#F1E8E0"):
    """the whole flat cloth as one picture: the check inside, near the hem a denser zigzag band between red lines, then a plain white edge"""
    n=int(side/period*px); g=(np.arange(n)+.5)/px; m=np.zeros((n,n),"f4"); U_,V_=np.meshgrid(g,g,indexing="xy"); x=U_%1; y=V_%1
    for ox,oy in((0,0),(.5,.5),(1,1),(1,0),(0,1),(-.5,.5),(.5,-.5),(1.5,.5),(.5,1.5)):
        u,v=x-ox,y-oy; m=np.maximum(m,(np.abs(u+.25*v)<.235)&(np.abs(v)<.185))
        for k in(-1,1): m=np.maximum(m,(np.abs(v)<.095)&(np.abs(u-k*.25-(v-k*.25)*.9)<.055)); m=np.maximum(m,(np.abs(u-k*.27)<.045)&(np.abs(v)<.10))
    D=np.minimum(np.minimum(U_,V_),n/px-np.maximum(U_,V_))*period; along=np.where(np.minimum(U_,n/px-U_)<np.minimum(V_,n/px-V_),V_,U_); zz=np.abs(((along*1.6+0*D)%1)-.5)*2; band=(np.abs(((D/.13+zz*.9)%1)-.5)<.27)
    m=np.where(D<1.02,band,m); 
    for a_,b_,val in((0,.14,0),(.14,.20,1),(.20,.25,0),(.25,.36,1),(.36,.42,0),(.90,.96,0),(.96,1.05,1),(1.05,1.10,0)): m=np.where((D>=a_)&(D<b_),val,m)
    m=m.astype("f4"); m=(m*2+np.roll(m,1,0)+np.roll(m,-1,0)+np.roll(m,1,1)+np.roll(m,-1,1))/6; c=lin(white)*(1-m[...,None])+lin(red)*m[...,None]; im=bpy.data.images.new("square",n,n,float_buffer=True); im.colorspace_settings.name="Linear Rec.709"; im.pixels.foreach_set(np.concatenate([c,np.ones((n,n,1))],2).astype("f4").ravel()); im.pack(); print("cloth picture",n); return im
def squaremat(side,period=.105):
    m=mat("cloth","#F3F1EC",.88,sss=.05,sheen=.15,scale=.04,radius=(1,.9,.8),spec=.12); T=m.node_tree; uv=T.nodes.new("ShaderNodeUVMap"); uv.uv_map="uv"; mp=T.nodes.new("ShaderNodeMapping"); T.links.new(uv.outputs[0],mp.inputs[0]); mp.inputs["Scale"].default_value=(1/side,)*3; t=T.nodes.new("ShaderNodeTexImage"); t.image=square_image(side,period); t.extension="EXTEND"; T.links.new(mp.outputs[0],t.inputs[0]); T.links.new(t.outputs[0],T.nodes["Principled BSDF"].inputs["Base Color"]); return m
def clothmat(name,kind,period=.082,side=13.,col="#F3F1EC"):
    m=mat(name,col,.82,sss=.06,sheen=.25,scale=.05,radius=(1,.9,.8),spec=.2); T=m.node_tree; b=T.nodes["Principled BSDF"]; uv=T.nodes.new("ShaderNodeUVMap"); uv.uv_map="uv"; mp=T.nodes.new("ShaderNodeMapping"); T.links.new(uv.outputs[0],mp.inputs[0]); mp.inputs["Scale"].default_value=(1/period,)*3
    if kind=="plain": b.inputs["Roughness"].default_value=.92; b.inputs["Sheen Weight"].default_value=.10; b.inputs["Specular IOR Level"].default_value=.08
    if kind=="shemagh":
        t=T.nodes.new("ShaderNodeTexImage"); t.image=shemagh_image(); T.links.new(mp.outputs[0],t.inputs[0]); mx=T.nodes.new("ShaderNodeMix"); mx.data_type="RGBA"; mx.inputs[7].default_value=(*lin("#F4EEE6"),1); T.links.new(t.outputs[0],mx.inputs[6])
        s=T.nodes.new("ShaderNodeSeparateXYZ"); T.links.new(uv.outputs[0],s.inputs[0]); mi=T.nodes.new("ShaderNodeMath"); mi.operation="MINIMUM"; T.links.new(s.outputs[0],mi.inputs[0]); T.links.new(s.outputs[1],mi.inputs[1]); lt=T.nodes.new("ShaderNodeMath"); lt.operation="LESS_THAN"; lt.inputs[1].default_value=.0; T.links.new(mi.outputs[0],lt.inputs[0]); T.links.new(lt.outputs[0],mx.inputs[0]); T.links.new(mx.outputs[2],b.inputs["Base Color"])
    n=T.nodes.new("ShaderNodeTexWave"); n.inputs["Scale"].default_value=9; n.inputs["Distortion"].default_value=.0; T.links.new(uv.outputs[0],n.inputs[0]); bp=T.nodes.new("ShaderNodeBump"); bp.inputs["Strength"].default_value=0 if kind=="plain" else .03; bp.inputs["Distance"].default_value=.01; T.links.new(n.outputs[1],bp.inputs["Height"]); T.links.new(bp.outputs[0],b.inputs["Normal"]); return m
def cloth_object(X,UV,Fc,mt,thick=.026,hem="#D9B4AF",even=0):
    o=mesh("cloth",B(X),Fc,mt); l=o.data.uv_layers.new(name="uv"); vi=np.zeros(len(o.data.loops),"i4"); o.data.loops.foreach_get("vertex_index",vi); l.data.foreach_set("uv",UV[vi].astype("f4").ravel())
    k=o.modifiers.new('k','SMOOTH'); k.factor=.5; k.iterations=even
    s=o.modifiers.new("s","SUBSURF"); s.levels=s.render_levels=2; t=o.modifiers.new("t","SOLIDIFY"); t.thickness=thick; t.offset=0; m2=mat("hem",hem,.85,sheen=.2); o.data.materials.append(m2); t.material_offset_rim=1; return o
