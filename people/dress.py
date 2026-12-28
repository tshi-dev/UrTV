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
def agal(f,r,c=.088,seg=220,base=.085,col="#0E0D0D"):
    """two round cords one on the other, lying on the cloth over the cap"""
    m=mat("agal",col,.62,sheen=.12,spec=.3); a=np.linspace(0,2*math.pi,seg,endpoint=False); O=[]
    for k,hh in enumerate((-.86*c,.86*c)):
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
    fold=.075*(np.abs(np.sin((ax*4.6+(ny-y)*6.5+.7*np.sin(ax*3))/2))**.7*2-1)*sm(.45,1.1,ax)*sm(.05,.6,ny-y+.25*ax)*(.35+.65*(z>0))+.045*np.sin(ax*8-1.7*(ny-y))*sm(.35,1.1,ny-y); V=V+n0*(.055*sm(.05,.6,ny-y)+np.maximum(fold,-.05))[:,None]; o=mesh("thobe",B(V),F,mt); t=o.modifiers.new("t","SOLIDIFY"); t.thickness=.03
    if p.get('plain_robe'): return V,F
    g,r,cz=neckring(P,ny+.12,tilt=tilt); hh=p.get("collar_h",.36); K=9; gap=.004; W=[]; a=np.concatenate([np.linspace(gap,2*math.pi-gap,150)]); ri=np.interp((a+math.pi)%(2*math.pi)-math.pi,np.r_[g,math.pi],np.r_[r,r[0]]); rows=[]
    for s_,off in((0,.062),(1,.028)):
        for j in(range(K) if not s_ else reversed(range(K))):
            q=j/(K-1); corner=np.clip(1-np.minimum(a-gap,2*math.pi-gap-a)/.16,0,1); H_=ny-.06+q*(hh-.025*corner**2.2); R=ri+off+.015*(1-q); zz=cz+R*np.cos(a); rows.append(np.stack([R*np.sin(a),H_+tilt*(zz-.4),zz],1))
    n=len(a); c=mesh("collar",B(np.concatenate(rows)),[(i*n+j,i*n+j+1,(i+1)*n+j+1,(i+1)*n+j) for i in range(len(rows)-1) for j in range(n-1)],mt); s=c.modifiers.new("s","SUBSURF"); s.levels=s.render_levels=1
    front=V[(np.abs(V[:,0])<.05)&(V[:,2]>.2)]; front=front[np.argsort(-front[:,1])]; ys=np.linspace(ny-.10+tilt*(cz+ri[0]-.4),front[:,1].min()+.05,40); zf=np.interp(ys,front[::-1,1],front[::-1,2]); xs=np.linspace(-.085,.085,7); pr=.026*np.array([.0,1,1,1,1,1,.0]); L=np.concatenate([np.stack([xs,np.full(7,y_),z_+pr],1) for y_,z_ in zip(ys,zf)]); mesh("strip",B(L),[(i*7+j,i*7+j+1,(i+1)*7+j+1,(i+1)*7+j) for i in range(39) for j in range(6)],mt)
    bm=mat("button","#F7F5F0",.25,coat=.4)
    for y_ in(ys[0]-.10,ys[0]-.75,ys[0]-1.4): 
        if y_>ys[-1]: ball("button",np.array([0,y_,np.interp(y_,ys[::-1],zf[::-1])+.030]),.036,bm,20)
    return V,F
def torso_solid(V,F): return B(V),F
def under(p,m):
    """takes away the skin that the robe covers, so it can never show through"""
    import bmesh; o=bpy.data.objects["head"]; t=bmesh.new(); t.from_mesh(o.data); y=m.gn[1]-p.get("collar_drop",.60)-.08; bmesh.ops.delete(t,geom=[v for v in t.verts if v.co.z+.32*(-v.co.y-.4)<y+(.45 if abs(v.co.x)>1.15 else 0)],context="VERTS"); t.to_mesh(o.data); t.free()
def rounded(a,b,r):
    """distance to two borders that meet in a round corner"""
    k=r-np.hypot(np.maximum(r-a,0),np.maximum(r-b,0)); return np.where((a<r)&(b<r),k,np.minimum(a,b))
def clip(V,F,g):
    """keeps where g>0; new points are set exactly on the line, so the edge is clean"""
    W=[tuple(v) for v in V]; D=list(g); N={}; O=[]
    def mid(i,j):
        k=(min(i,j),max(i,j))
        if k not in N: t=g[k[0]]/(g[k[0]]-g[k[1]]); N[k]=len(W); W.append(tuple(V[k[0]]*(1-t)+V[k[1]]*t)); D.append(0.)
        return N[k]
    for f in F:
        f=[int(i) for i in f if i>=0]; q=[]
        for i,j in zip(f,f[1:]+f[:1]):
            if g[i]>0: q.append(i)
            if (g[i]>0)!=(g[j]>0): q.append(mid(i,j))
        if len(q)>2: O.append(q+[-1]*(5-len(q)))
    u=np.unique([i for f in O for i in f if i>=0]); m=-np.ones(len(W)+1,int); m[u]=np.arange(len(u)); return np.array(W)[u],m[np.array(O)],np.array(D)[u]
def bisht(P,Q,N,m,p,col="#3A2417",gold="#B9924A"):
    """the cloak: hangs open from the shoulders over the thobe, a gold band along both edges and round the neck"""
    ny=m.gn[1]-p.get("collar_drop",.60); tilt=-.32; yy=P[:,1]-tilt*(P[:,2]-.4); V,F,u=sub(P+N*(.24-.12*sm(ny-.3,ny+.3,yy))[:,None],Q,yy<ny+.34); V=lap(V,F,90); n=normals(V,F); x,y,z=V.T; ax=np.abs(x); V=V+n*(.05+.09*sm(.9,1.6,ax)+.03*np.sin(ax*8+y*1.5)*sm(.6,1.4,ax)*(z>0))[:,None]
    o=mesh("b",B(V),F); W,Q2=subdiv(B(V),F,2); bpy.data.objects.remove(o); V=H(W); x,y,z=V.T; ax=np.abs(x); yy=y-tilt*(z-.4); top=ny+.20; V2,F2,dist=clip(V,Q2,rounded(ax-(.33+.10*np.clip(top-yy,0,3))+3*np.maximum(.45-z,0),top-yy,.55)); u2=np.arange(len(V2))
    M=mat("bisht",col,.72,sheen=.5,spec=.25); T=M.node_tree; b=T.nodes["Principled BSDF"]; a=T.nodes.new("ShaderNodeAttribute"); a.attribute_name="edge"; r=T.nodes.new("ShaderNodeValToRGB"); r.color_ramp.interpolation="CONSTANT"; e=r.color_ramp.elements; L=[(0,gold),(.058,"#7A5A24"),(.066,gold),(.080,col)]
    while len(e)<4: e.new(.5)
    for k,(q,h) in zip(e,L): k.position=q; k.color=(*lin(h),1)
    T.links.new(a.outputs["Fac"],r.inputs[0]); T.links.new(r.outputs[0],b.inputs["Base Color"]); mt=T.nodes.new("ShaderNodeMath"); mt.operation="LESS_THAN"; mt.inputs[1].default_value=.080; T.links.new(a.outputs["Fac"],mt.inputs[0]); k=T.nodes.new("ShaderNodeMath"); k.operation="MULTIPLY"; k.inputs[1].default_value=.55; T.links.new(mt.outputs[0],k.inputs[0]); T.links.new(k.outputs[0],b.inputs["Metallic"])
    o=mesh("bisht",B(V2),F2,M); attr(o,"edge",dist[u2],"FLOAT"); s=o.modifiers.new("t","SOLIDIFY"); s.thickness=.045; return V2,F2
