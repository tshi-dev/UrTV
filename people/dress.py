"""taqiyah, agal, thobe with collar"""
from bl import *; import head as hd
sm=hd.smooth
def lap(V,Q,n,mask=None,lam=.5):
    i=np.concatenate([Q[:,k] for k in range(4)]); j=np.concatenate([Q[:,(k+1)%4] for k in range(4)]); d=np.maximum(np.bincount(i,minlength=len(V))+np.bincount(j,minlength=len(V)),1)[:,None]
    for _ in range(n): S=np.stack([np.bincount(i,V[j,a],len(V))+np.bincount(j,V[i,a],len(V)) for a in range(3)],1); W=S/d-V; V=V+lam*W*(1 if mask is None else mask[:,None])
    return V
def sub(V,Q,keep):
    f=Q[keep[Q].all(1)]; u=np.unique(f); m=-np.ones(len(V),int); m[u]=np.arange(len(u)); return V[u],m[f],u
def cut(V,Q,dist,axis,sgn):
    """keep where dist>0 and draw the last row exactly onto the line, so that the edge is clean"""
    k=(dist[Q]>0).any(1); f=Q[k]; u=np.unique(f); W=V.copy(); o=u[dist[u]<0]; return W,f,u,o
class Ring:
    """the agal's plane: front a little higher than the back, as in the photographs"""
    def __init__(s,P,e,p):
        s.top=P[:,1].max(); hat=P[(P[:,1]>e["c"][1]+.5)]; s.cz=(hat[:,2].min()+hat[:,2].max())/2; s.y0=e["c"][1]+p.get("agal_y",.97); s.t=p.get("agal_tilt",.13)
    def h(s,P): return P[:,1]-(s.y0+s.t*(P[:,2]-s.cz))
def taqiyah(P,Q,N,r,off=.03):
    low=r.h(P)+.33+.10*np.clip(-(P[:,2]-r.cz),0,2); W,f,u,o=cut(P+N*off,Q,low,1,1); W[o,1]-=low[o]; m=-np.ones(len(P),int); m[u]=np.arange(len(u)); return W[u],m[f]
def agal(f,r,c=.098,seg=220,base=.10,col="#0E0D0D"):
    """two round cords one on the other, lying on the cloth over the cap"""
    m=mat("agal",col,.62,sheen=.12,spec=.3); a=np.linspace(0,2*math.pi,seg,endpoint=False); O=[]
    for k,hh in enumerate((-.92*c,.95*c)):
        R=np.zeros(seg)+.9; d=np.stack([np.sin(a),0*a,np.cos(a)],1); lo,hi=np.full(seg,.3),np.full(seg,1.8)
        pt=lambda R:np.stack([d[:,0]*R,r.y0+hh+r.t*d[:,2]*R,r.cz+d[:,2]*R],1)
        for _ in range(24): R=(lo+hi)/2; o=f(pt(R))>base+c*.80; hi=np.where(o,R,hi); lo=np.where(o,lo,R)
        F=np.fft.rfft(R); F[7:]=0; R=np.fft.irfft(F,seg)+(0 if k else .012); P=pt(R); t=np.roll(P,-1,0)-np.roll(P,1,0); t/=np.linalg.norm(t,axis=1)[:,None]; n=np.cross(t,[0,1,0]); n/=np.linalg.norm(n,axis=1)[:,None]; b=np.cross(n,t); J=20; q=np.linspace(0,2*math.pi,J,endpoint=False); V=np.concatenate([P+c*(n*math.cos(x)+b*math.sin(x)) for x in q]); O.append(mesh("agal",B(V),[(i*seg+j,i*seg+(j+1)%seg,((i+1)%J)*seg+(j+1)%seg,((i+1)%J)*seg+j) for i in range(J) for j in range(seg)],m))
        T=m.node_tree
        if k==0: # fine wound thread
            uv=T.nodes.new("ShaderNodeTexCoord"); w=T.nodes.new("ShaderNodeTexWave"); w.wave_type="BANDS"; w.bands_direction="DIAGONAL"; w.inputs["Scale"].default_value=9; T.links.new(uv.outputs["Object"],w.inputs[0]); bp=T.nodes.new("ShaderNodeBump"); bp.inputs["Strength"].default_value=.15; bp.inputs["Distance"].default_value=.012; T.links.new(w.outputs[1],bp.inputs["Height"]); T.links.new(bp.outputs[0],T.nodes["Principled BSDF"].inputs["Normal"])
    return O
def neckring(P,y,zc=None,tilt=0,seg=96):
    """outline of the neck at a height, smooth: radius by angle around its own middle"""
    yy=P[:,1]-tilt*(P[:,2]-.4); b=P[(np.abs(yy-y)<.05)&(np.abs(P[:,0])<.95)&(P[:,2]>-1.2)]; c=np.array([0,(b[:,2].min()+b[:,2].max())/2]); a=np.arctan2(b[:,0],b[:,2]-c[1]); R=np.hypot(b[:,0],b[:,2]-c[1]); g=np.linspace(-math.pi,math.pi,seg,endpoint=False); r=np.array([np.median(R[np.argsort(np.abs((a-x+math.pi)%(2*math.pi)-math.pi))[:12]]) for x in g]); F=np.fft.rfft(r); F[6:]=0; return g,np.fft.irfft(F,seg),c[1]
def thobe(P,Q,N,m,p):
    """body cloth over the shoulders with a standing collar and a buttoned strip. returns (vertices, faces) for the cloth to lie on"""
    ny=m.gn[1]-p.get("collar_drop",.60); col=p.get("robe","#F4F2EE"); mt=mat("thobe",col,.78,sss=.05,sheen=.2,scale=.05,radius=(1,.9,.8),spec=.2); tilt=-.32
    yy=P[:,1]-tilt*(P[:,2]-.4); low=yy<ny+.30; V,F,u=sub(P+N*(.10-.055*sm(ny-.25,ny+.2,yy))[:,None],Q,low); V=lap(V,F,60); n0=normals(V,F); x,y,z=V.T; ax=np.abs(x)
    fold=.040*np.sin(ax*4.6+(ny-y)*6.5+.7*np.sin(ax*3))*sm(.45,1.1,ax)*sm(.05,.6,ny-y+.25*ax)*(.35+.65*(z>0))+.026*np.sin(ax*8-1.7*(ny-y))*sm(.35,1.1,ny-y); V=V+n0*fold[:,None]; o=mesh("thobe",B(V),F,mt); t=o.modifiers.new("t","SOLIDIFY"); t.thickness=.03
    if p.get('plain_robe'): return V,F
    g,r,cz=neckring(P,ny+.12,tilt=tilt); hh=p.get("collar_h",.36); K=9; gap=.004; W=[]; a=np.concatenate([np.linspace(gap,2*math.pi-gap,150)]); ri=np.interp((a+math.pi)%(2*math.pi)-math.pi,np.r_[g,math.pi],np.r_[r,r[0]]); rows=[]
    for s_,off in((0,.085),(1,.045)):
        for j in(range(K) if not s_ else reversed(range(K))):
            q=j/(K-1); corner=np.clip(1-np.minimum(a-gap,2*math.pi-gap-a)/.16,0,1); H_=ny-.06+q*(hh-.025*corner**2.2); R=ri+off+.015*(1-q); zz=cz+R*np.cos(a); rows.append(np.stack([R*np.sin(a),H_+tilt*(zz-.4),zz],1))
    n=len(a); c=mesh("collar",B(np.concatenate(rows)),[(i*n+j,i*n+j+1,(i+1)*n+j+1,(i+1)*n+j) for i in range(len(rows)-1) for j in range(n-1)],mt); s=c.modifiers.new("s","SUBSURF"); s.levels=s.render_levels=1
    front=V[(np.abs(V[:,0])<.05)&(V[:,2]>.2)]; front=front[np.argsort(-front[:,1])]; ys=np.linspace(ny-.10+tilt*(cz+ri[0]-.4),front[:,1].min()+.05,40); zf=np.interp(ys,front[::-1,1],front[::-1,2]); xs=np.linspace(-.085,.085,7); pr=.026*np.array([.0,1,1,1,1,1,.0]); L=np.concatenate([np.stack([xs,np.full(7,y_),z_+pr],1) for y_,z_ in zip(ys,zf)]); mesh("strip",B(L),[(i*7+j,i*7+j+1,(i+1)*7+j+1,(i+1)*7+j) for i in range(39) for j in range(6)],mt)
    bm=mat("button","#F7F5F0",.25,coat=.4)
    for y_ in(ys[0]-.10,ys[0]-.75,ys[0]-1.4): 
        if y_>ys[-1]: ball("button",np.array([0,y_,np.interp(y_,ys[::-1],zf[::-1])+.030]),.036,bm,20)
    return V,F
def torso_solid(V,F): return B(V),F
def slice_(V,Q,top,tilt,h0=.47,k=.10):
    """cuts the front opening and the neck exactly along straight lines"""
    import bmesh; t=bmesh.new(); vs=[t.verts.new(v) for v in V.tolist()]; [t.faces.new([vs[int(i)] for i in q]) for q in Q]
    def bis(co,no,test): g=[f for f in t.faces if test(f.calc_center_median())]; bmesh.ops.bisect_plane(t,geom=g+list({e for f in g for e in f.edges})+list({v for f in g for v in f.verts}),plane_co=co,plane_no=no,dist=1e-5)
    # yy=y-tilt*(z-.4); opening |x|=h0+k*(top-yy); neck yy=top
    bis((0,top,.4),(0,1,-tilt),lambda c:True)
    for s in(1,-1): bis((s*h0,top,.4),(s,k,-k*tilt),lambda c,s=s:c.z>.1 and c.x*s>-.1)
    def out(c): yy=c.y-tilt*(c.z-.4); return yy>top or (c.z>.2 and abs(c.x)<h0+k*max(top-yy,0))
    bmesh.ops.delete(t,geom=[f for f in t.faces if out(f.calc_center_median())],context="FACES"); bmesh.ops.triangulate(t,faces=[f for f in t.faces if len(f.verts)>4]); t.verts.index_update(); W=np.array([v.co[:] for v in t.verts]); F=[[v.index for v in f.verts] for f in t.faces]; t.free(); return W,np.array([f if len(f)==4 else f+[-1] for f in F])
def bisht(P,Q,N,m,p,col="#3A2417",gold="#C79A3E"):
    """the cloak: hangs open from the shoulders over the thobe, a gold band along both edges and round the neck"""
    ny=m.gn[1]-p.get("collar_drop",.60); tilt=-.32; yy=P[:,1]-tilt*(P[:,2]-.4); V,F,u=sub(P+N*(.24-.12*sm(ny-.3,ny+.3,yy))[:,None],Q,yy<ny+.34); V=lap(V,F,90); n=normals(V,F); x,y,z=V.T; ax=np.abs(x); V=V+n*(.05+.03*np.sin(ax*8+y*1.5)*sm(.6,1.4,ax)*(z>0))[:,None]
    o=mesh("b",B(V),F); W,Q2=subdiv(B(V),F,2); bpy.data.objects.remove(o); V=H(W); x,y,z=V.T; ax=np.abs(x); yy=y-tilt*(z-.4); top=ny+.20; half=.47+.10*np.clip(top-yy,0,3); side=np.where(z>.2,ax-half,9.); dn=top-yy; dist=np.minimum(side,dn); V2,F2=slice_(V,Q2,top,tilt); x,y,z=V2.T; ax=np.abs(x); yy=y-tilt*(z-.4); dist=np.minimum(np.where(z>.2,ax-(.47+.10*np.clip(top-yy,0,3)),9.),top-yy); u2=np.arange(len(V2)); dist=np.maximum(dist,0)
    M=mat("bisht",col,.72,sheen=.5,spec=.25); T=M.node_tree; b=T.nodes["Principled BSDF"]; a=T.nodes.new("ShaderNodeAttribute"); a.attribute_name="edge"; r=T.nodes.new("ShaderNodeValToRGB"); r.color_ramp.interpolation="CONSTANT"; e=r.color_ramp.elements; L=[(0,gold),(.17,"#8C6420"),(.185,gold),(.215,col)]
    while len(e)<4: e.new(.5)
    for k,(q,h) in zip(e,L): k.position=q; k.color=(*lin(h),1)
    T.links.new(a.outputs["Fac"],r.inputs[0]); T.links.new(r.outputs[0],b.inputs["Base Color"]); mt=T.nodes.new("ShaderNodeMath"); mt.operation="LESS_THAN"; mt.inputs[1].default_value=.215; T.links.new(a.outputs["Fac"],mt.inputs[0]); k=T.nodes.new("ShaderNodeMath"); k.operation="MULTIPLY"; k.inputs[1].default_value=.55; T.links.new(mt.outputs[0],k.inputs[0]); T.links.new(k.outputs[0],b.inputs["Metallic"])
    o=mesh("bisht",B(V2),F2,M); attr(o,"edge",dist[u2],"FLOAT"); s=o.modifiers.new("t","SOLIDIFY"); s.thickness=.045; return V2,F2

def cutout(V,F,g,grad):
    """keeps where g>0; the border is drawn exactly onto g=0"""
    pos=g>0; k=(pos[F]).sum(1)>=3; f=F[k]; E=np.sort(np.concatenate([f[:,[i,(i+1)%4]] for i in range(4)]),1); e,c=np.unique(E,axis=0,return_counts=True); b=np.unique(e[c==1]); b=b[np.abs(g[b])<.12]; W=V.copy(); W[b]-=grad[b]*g[b][:,None]; u=np.unique(f); m=-np.ones(len(V),int); m[u]=np.arange(len(u)); return W[u],m[f],b
def solid(parts,vox,n):
    import bmesh; from cloth import Field
    b=bmesh.new()
    for v,f in parts:
        t=bmesh.new(); vs=[t.verts.new(x) for x in v.tolist()]; [t.faces.new([vs[int(i)] for i in q if i>=0]) for q in f]; bmesh.ops.holes_fill(t,edges=[e for e in t.edges if e.is_boundary],sides=0); bmesh.ops.triangulate(t,faces=[q for q in t.faces if len(q.verts)>4]); bmesh.ops.recalc_face_normals(t,faces=t.faces[:]); me=bpy.data.meshes.new("t"); t.to_mesh(me); t.free(); b.from_mesh(me)
    me=bpy.data.meshes.new("s"); b.to_mesh(me); b.free(); o=bpy.data.objects.new("s",me); bpy.context.scene.collection.objects.link(o); r=o.modifiers.new("r","REMESH"); r.mode="VOXEL"; r.voxel_size=vox; bpy.context.view_layer.update(); e=o.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh(); W=np.zeros(len(e.vertices)*3,"f4"); e.vertices.foreach_get("co",W); L=np.zeros(len(e.loops),"i4"); e.loops.foreach_get("vertex_index",L); W=H(W.reshape(-1,3).astype(float)); Q=L.reshape(-1,4).copy(); bpy.data.objects.remove(o); return lap(W,Q,n),Q
def shayla(C,Q,robe,m,p,col="#1B1A1E"):
    """the scarf: close round the face, soft folds from the chin backwards, one gathered turn round the neck"""
    from cloth import clothmat,Field
    mt=mat("shayla",col,.62,sheen=.45,spec=.3); eye,ch=m.c,m.gn; V,F=solid([(C,Q),(B(robe[0]),robe[1])],.045,45); n=normals(V,F); n=-n if (n*(V-V.mean(0))).sum()<0 else n; x,y,z=V.T
    dy,dz=y-(ch[1]-.1),z-(ch[2]-.35); ph=np.arctan2(dy,-dz); dist=np.hypot(dy,dz); fo=.030*np.maximum(0,np.sin(ph*11+.5*np.sin(ph*3)))*sm(.45,1.0,dist)*(1-sm(1.5,2.3,dist))*sm(.35,.7,np.abs(x)); hat=.03*sm(eye[1]+.5,eye[1]+1.2,y)
    V=V+n*(.085+fo+hat)[:,None]; x,y,z=V.T; top,bot=eye[1]+.76,ch[1]-.03; cy,ry=(top+bot)/2,(top-bot)/2; rx=p.get("oval",.80); q=np.maximum(((np.abs(x)/rx)**2.3+(np.abs(y-cy)/ry)**2.3),1e-9)**(1/2.3); g=np.where(z>.35,(q-1)*rx,9.); gr=np.stack([x,y-cy,0*x],1); gr/=np.linalg.norm(gr,axis=1)[:,None]+1e-9
    low=y-(ch[1]-1.25); g2=np.where(low<0,-9.,g); W,f,b=cutout(V,F,g2,gr); o=mesh("hood",B(W),f,mt); s=o.modifiers.new("s","SMOOTH"); s.factor=.5; s.iterations=2; t=o.modifiers.new("t","SOLIDIFY"); t.thickness=.045; t.offset=1
    # the turn round the neck
    S=Field([(C,Q),(B(robe[0]),robe[1])]); T=np.linspace(0,2*math.pi,241); J=np.linspace(0,1,64); R=np.zeros((64,241))
    for i,s_ in enumerate(J):
        yy=ch[1]-.30-.98*s_-.10*np.cos(T)+.16*np.sin(T+.5)*(s_-.3); rr=np.linspace(2.6,.2,140); d=np.stack([S(np.stack([np.sin(T)*r,yy,.42+np.cos(T)*r],1)) for r in rr]); k=np.argmax(d<.13,0); R[i]=rr[k]
    R=np.minimum(R,1.55); K=np.hanning(15); K/=K.sum()
    for _ in range(3): R=np.apply_along_axis(lambda a:np.convolve(np.pad(a[:-1],7,"wrap"),K,"valid"),1,R); R=np.concatenate([R,R[:,:1]],1); R=np.apply_along_axis(lambda a:np.convolve(np.pad(a,7,"edge"),K,"valid"),0,R)
    P=[]
    for i,s_ in enumerate(J):
        yy=ch[1]-.30-.98*s_-.10*np.cos(T)+.16*np.sin(T+.5)*(s_-.3); env=math.sin(math.pi*min(1,max(0,s_)))**.5; w=s_*5.2+.35*np.sin(T+1)+.12*np.sin(3*T); pl=np.abs(np.sin(w*math.pi/1.3))**.8; r=R[i]+.05+.13*env+.075*pl*env+.02*np.sin(T*5+s_*7)*env; P.append(np.stack([np.sin(T)*r,yy+.03*pl,.42+np.cos(T)*r],1))
    P=np.concatenate(P); o=mesh("turn",B(P),[(i*241+j,i*241+j+1,(i+1)*241+j+1,(i+1)*241+j) for i in range(63) for j in range(240)],mt); s=o.modifiers.new("s","SUBSURF"); s.levels=s.render_levels=1; t=o.modifiers.new("t","SOLIDIFY"); t.thickness=.04
