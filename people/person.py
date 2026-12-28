"""skin, eyes, teeth, brows and beard on the head"""
from bl import *; import head as hd,json,hashlib
sm=hd.smooth; sig=lambda x:1/(1+np.exp(-np.clip(x,-40,40)))
SKIN=dict(light=("#D9A27C","#C9745C","#B4614F"),tan=("#C08A64","#B0664F","#9A5446"),brown=("#9C6440","#8A4A35","#7A3E33"),deep=("#6E432B","#653226","#582C26"),fair=("#E6B898","#D88674","#C06A5C"),warm=("#D0966C","#BD6A51","#A85648"))
class Marks:
    """places on the calm head; everything painted is placed by these"""
    def __init__(s,V,e):
        s.c,s.r=e["c"],e["r"]; g=lambda i:V[i]; s.st,s.mc,s.sn,s.tip,s.gn,s.na,s.al=map(g,(hd.ST,hd.MC,hd.SN,hd.TIP,hd.GN,hd.NA,hd.AL)); s.lt,s.lb=V[455],V[2392]
def lips(P,m,soft=.006):
    ax=np.abs(P[:,0]); w=m.mc[0]*1.04; t=np.clip(ax/w,0,1); ym=m.st[1]+(m.mc[1]-m.st[1])*t**2
    top=ym+(m.lt[1]-m.st[1])*np.clip(1-t**2.2,0,1)*(1-.16*np.exp(-(ax/.035)**2)); bot=ym-(m.st[1]-m.lb[1])*np.clip(1-t**2.6,0,1)
    return sig((top-P[:,1])/soft)*sig((P[:,1]-bot)/soft)*sig((w-ax)/soft)*(P[:,2]>m.mc[2]-.12)
def browline(P,m,q):
    """0..1 along the brow, its middle height and half width"""
    ax=np.abs(P[:,0]); x0,x1=q.get("in",.10),q.get("out",.67); t=(ax-x0)/(x1-x0); u=np.clip(t,0,1); c=m.c[1]+m.r*q.get("up",1.20)+q.get("arch",.06)*np.sin(u*math.pi*.78)-q.get("tail",.10)*np.clip(u-.6,0,1)*2; h=q.get("thick",.064)*(1-.68*u**1.8); return t,c,h
def browmask(P,m,q):
    t,c,h=browline(P,m,q); return sm(-.06,.36,t)*(1-sm(.9,1.04,t))*np.clip(1.25-((P[:,1]-c)/h)**2,0,1)*(P[:,2]>m.c[2]-.1)
def beardmask(P,N,m,q):
    """where the beard grows on the calm face: follows the jaw, thin at its upper edge"""
    ax=np.abs(P[:,0]); y=P[:,1]; f=q.get("soft",.06); top=np.interp(ax,[0,m.mc[0]*1.15,.52,.74,.9],[m.st[1]-.05,m.mc[1]+.03,m.mc[1]+.17+q.get("cheek",0),m.c[1]-.12,m.c[1]+.05])
    side=sig((top-y)/f)*sig((ax-m.mc[0]*1.22)/.018)*q.get("sides",1.); chin=sig((m.lb[1]-.075-y)/.014)*sig((m.mc[0]*1.3-ax)/.03)*q.get("chin",1.); soul=np.exp(-(ax/.05)**2)*sig((m.lb[1]-.012-y)/.01)*sig((y-m.lb[1]+.12)/.02)*.8*q.get("chin",1.)
    ut=m.sn[1]-.03-.10*np.clip(ax/(m.mc[0]*1.35),0,1)**1.8; must=sig((ut-y)/.012)*sig((y-m.lt[1]+.03*np.clip(ax/m.mc[0],0,1)-.008)/.01)*sig((m.mc[0]*1.32-ax)/.025)*(1-.55*np.exp(-(ax/.03)**2))*q.get("must",1.); drop=sig((ax-m.mc[0]*1.08)/.022)*sig((m.mc[0]*1.36-ax)/.035)*sig((m.mc[1]+.05-y)/.02)*sig((y-m.lb[1]+.1)/.02)*min(q.get("must",1.),q.get("chin",1.))
    B=np.maximum.reduce([side,chin,must,soul,drop]); B*=(1-lips(P,m,.01))*sm(.66,.98,P[:,2]+.42*np.clip(m.mc[1]-y,0,.5))*(1-sm(.93,.97,ax)*(y>m.sn[1]-.25)); under=sm(-.02+q.get("under",0),.20+q.get("under",0),m.gn[1]-y+.55*np.clip(m.gn[2]-.25-P[:,2],0,9)*.35); return B*(1-under)*sm(-.90,-.35,N[:,1])
def field(V,Q,N,w,n,rng):
    a,b,c,d=[V[Q[:,i]] for i in range(4)]; A=np.linalg.norm(np.cross(c-a,d-b),axis=1)*w[Q].mean(1); I=rng.choice(len(Q),n,p=A/A.sum()); u,v=rng.random((2,n,1)); W=np.concatenate([(1-u)*(1-v),u*(1-v),u*v,(1-u)*v],1); return I,W
at=lambda X,Q,I,W:np.einsum("nij,ni->nj",X[Q[I]],W)
def strands(name,P,mt,r0,r1=None):
    n,k,_=P.shape; c=bpy.data.hair_curves.new(name); c.add_curves([k]*n); c.points.foreach_set("position",P.astype("f4").ravel()); t=np.linspace(0,1,k); r=r0*(1-t)+(r0*.3 if r1 is None else r1)*t; c.points.foreach_set("radius",np.tile(r,n).astype("f4")); c.materials.append(mt); o=bpy.data.objects.new(name,c); bpy.context.scene.collection.objects.link(o); return o
def grow(P,N,D,L,rng,k=5,lift=.4,jit=.2,settle=.4):
    n=len(P); D=D+rng.normal(0,jit,(n,3)); D-=(D*N).sum(1)[:,None]*N; D/=np.linalg.norm(D,axis=1)[:,None]+1e-9; L=np.broadcast_to(L,(n,))[:,None]*rng.uniform(.7,1.15,(n,1)); O=np.zeros((n,k,3))
    for i,q in enumerate(np.linspace(0,1,k)): O[:,i]=P-N*.004+L*(D*q*math.cos(lift*.5)+N*lift*q*(1-settle*q))
    return O
def hairmat(name,col,rough=.45):
    m=bpy.data.materials.new(name); m.use_nodes=True; b=m.node_tree.nodes["Principled BSDF"]; b.inputs["Base Color"].default_value=(*lin(col),1); b.inputs["Roughness"].default_value=rough; b.inputs["Specular IOR Level"].default_value=.35; return m
def eyemat(p):
    """white, iris and pupil painted by the angle from the look"""
    m=bpy.data.materials.new("eye"); m.use_nodes=True; T=m.node_tree; b=T.nodes["Principled BSDF"]; b.inputs["Roughness"].default_value=.3; b.inputs["Specular IOR Level"].default_value=.3; b.inputs["Coat Weight"].default_value=.55; b.inputs["Coat Roughness"].default_value=.02
    c=T.nodes.new("ShaderNodeTexCoord"); s=T.nodes.new("ShaderNodeSeparateXYZ"); T.links.new(c.outputs["Object"],s.inputs[0]); n=T.nodes.new("ShaderNodeVectorMath"); n.operation="NORMALIZE"; T.links.new(c.outputs["Object"],n.inputs[0]); T.links.new(n.outputs[0],s.inputs[0]); a=T.nodes.new("ShaderNodeMath"); a.operation="ARCCOSINE"; g=T.nodes.new("ShaderNodeMath"); g.operation="MULTIPLY"; g.inputs[1].default_value=-1; T.links.new(s.outputs[1],g.inputs[0]); T.links.new(g.outputs[0],a.inputs[0])
    r=T.nodes.new("ShaderNodeValToRGB"); T.links.new(a.outputs[0],r.inputs[0]); e=r.color_ramp.elements; i=p.get("iris",.60); L=[(0,"#070505"),(i*.42,"#070505"),(i*.48,p.get("eyecol2","#7A4520")),(i*.80,p.get("eyecol","#3E2212")),(i*.93,"#1C0F09"),(i*1.0,"#2A1C16"),(i*1.07,"#EDE6DE"),(1.,"#E6D9CF")]
    while len(e)<len(L): e.new(.5)
    for k,(q,h) in zip(e,L): k.position=q; k.color=(*lin(h),1)
    T.links.new(r.outputs[0],b.inputs["Base Color"]); return m
def teeth(V,m,V1,mt,low=True):
    """two smooth rows on a curve behind the lips"""
    O=[]
    for up in ((1,0) if low else (1,)):
        d=np.zeros(3) if up else (V1[2392]-V[2392])*[0,1,1]; a=np.linspace(-1.25,1.25,97); w=m.mc[0]*(.98 if up else .9); z0=min(m.st[2],m.mc[2]+.2)-.035-(0 if up else .03); dep=.34; x=w*np.sin(a); zz=z0-dep*(1-np.cos(a)); scal=.012*np.abs(np.sin(a*5.2+ (0 if up else .3)))**.5
        y0=(V1[493][1]-.080) if up else m.st[1]-.055; y1=y0+(.17 if up else -.14); R=[]; J=np.linspace(0,1,7)
        for j in J: b=.022*math.sin(j*math.pi*.9+.15); R.append(np.stack([x*(1+b*.2),np.full_like(x,y0+(y1-y0)*j)+(0 if j>.2 else (scal if not up else -scal)*(-1))*0,zz+b-(1-scal/.012)*.010],1)+d)
        P=np.concatenate(R); n=len(a); O.append(mesh("teeth",B(P),[(i*n+j,i*n+j+1,(i+1)*n+j+1,(i+1)*n+j) for i in range(6) for j in range(n-1)],mt))
    return O
def skin(P,N,m,p):
    b,r,l=[lin(h) for h in SKIN[p.get("skin","tan")]]; C=np.tile(b,(len(P),1)); mix=lambda C,c,w:C+(np.array(c)-C)*w[:,None]; ax=np.abs(P[:,0]); G=lambda x,y,sx,sy:np.exp(-((ax-x)/sx)**2-((P[:,1]-y)/sy)**2)*(P[:,2]>.6)
    C=mix(C,r,.34*G(.46,m.sn[1]+.12,.22,.20)); C=mix(C,r,.42*G(0,m.tip[1],.15,.13)); C=mix(C,r,.35*np.clip((ax-.78)/.1,0,1)*(P[:,1]>m.sn[1]-.2)); C=mix(C,b*.66,p.get('lidshade',.26)*np.exp(-(np.abs(np.linalg.norm((P-m.c*np.stack([np.sign(P[:,0]),P[:,0]*0+1,P[:,0]*0+1],1))[:,:2]*[1,1.2],axis=1)-m.r*1.02)/.07)**2)*(P[:,2]>m.c[2]))
    if p.get("beard"): C=mix(C,lin(p["hair"])*.6+b*.12,p["beard"].get("tint",.55)*beardmask(P,N,m,p["beard"]))
    C=mix(C,lin(p["hair"])*.7+b*.2,.55*browmask(P,m,p.get("brow",{}))); C=mix(C,l*p.get("lipk",1.),.72*lips(P,m)); C=mix(C,lin("#4A1712"),sm(.03,.12,m.mc[2]+.13-P[:,2])*(ax<m.mc[0]*1.25)*(np.abs(P[:,1]-m.st[1])<.5)*(np.abs(P[:,2]-.95)<.42)*(P[:,1]>m.gn[1]+.1)*inside(P,m)); return C
def inside(P,m): return (P[:,2]<m.mc[2]+.05)*(np.abs(P[:,0])<m.mc[0]*1.35)*1.
def lash(X,Q,e,p,rng):
    """short lashes along the edge of the upper lid, found by looking out from the middle of the eye"""
    from mathutils.bvhtree import BVHTree
    c=B(e["c"][None])[0]; near=(np.abs(X[:,0]-c[0])<.5)&(np.abs(X[:,2]-c[2])<.5)&(X[:,1]<c[1]+.05); q=Q[near[Q].all(1)]; T=BVHTree.FromPolygons(X.tolist(),q.tolist()); o=mathutils.Vector(c); r=e["r"]; A=[];E=[]
    for az in np.radians(np.linspace(-58,62,60)):
        for el in np.radians(np.arange(-6,70,1.5)):
            d=mathutils.Vector((math.sin(az)*math.cos(el),-math.cos(az)*math.cos(el),math.sin(el))); h=T.ray_cast(o,d,r*1.6)
            if h[0] is not None and h[3]>r*.95: A.append(az);E.append(el);break
    if len(A)<9: return print("lashes: no edge found")
    k=np.polyfit(A,E,5); q=p.get("lash",dict(n=70,len=.035,r=.0022)); n=q["n"]; a=np.sort(rng.uniform(min(A),max(A),n)); el=np.polyval(k,a); dr=lambda a,e_:np.stack([np.sin(a)*np.cos(e_),-np.cos(a)*np.cos(e_),np.sin(e_)],1); P=c+dr(a,el-.02)*r*1.03; L=q["len"]*(.6+.6*np.clip(a+.35,0,1))[:,None]; S=[]
    for t in np.linspace(0,1,5): S.append(P+L*(dr(a+.28*(a+.1),el*0+.05)*t+np.array([0,0,1.])*(1.0*t*t-.05*t)))
    S=np.stack(S,1); M=S.copy(); M[:,:,0]*=-1; strands("lashes",np.concatenate([S,M]),hairmat("lash","#120C09"),q["r"],.0006)
def face(p,x="calm",sub=2):
    """makes the head for one expression; gives back what cloth and dress need"""
    rng=np.random.default_rng(p.get("seed",3)); O,e,N0=hd.build(p,{"calm",x}); fb=hd.F[hd.G=="body"]; C,Q=subdiv(B(O["calm"]),fb,sub); X=subdiv(B(O[x]),fb,sub)[0] if x!="calm" else C; m=Marks(O["calm"],e); Pc=H(C); Nc=H(normals(C,Q)); Nx=normals(X,Q)
    sk=mat("skin",rough=.46,sss=.22,attrname="col",scale=.11,spec=.42); o=mesh("head",X,Q,sk); attr(o,"col",skin(Pc,Nc,m,p))
    em=eyemat(p); gx,gy=p.get("look",(0,0))
    for s in(1,-1):
        o=ball("eye",e["c"]*[s,1,1],e["r"],em); o.rotation_euler=(gy,0,gx)
    if x!="calm" or 1: teeth(O["calm"],m,O[x],mat("teeth","#EFE8DC",.22,sss=.1,scale=.03))
    lash(X,Q,e,p,rng)
    hm=hairmat("hair",p["hair"]); q=p.get("brow",{}); w=browmask(Pc,m,q); I,W=field(C,Q,Nc,w,q.get("n",2600),rng); R=at(Pc,Q,I,W); t,c,h=browline(R,m,q); s=np.sign(R[:,:1]); u=np.clip(1-t*2.6,0,1)[:,None]; v=((R[:,1]-c)/h)[:,None]; D=np.concatenate([s*(1-.5*u),.55*u+.10-.30*v-.35*np.clip(t[:,None]-.55,0,1),0*s-.15],1); r=at(X,Q,I,W); n=at(Nx,Q,I,W); n/=np.linalg.norm(n,axis=1)[:,None]; strands("brows",grow(r,n,B(D),q.get("len",.085),rng,lift=.18,jit=.07),hm,.0036,.0008)
    if p.get("beard"):
        q=p["beard"]; w=beardmask(Pc,Nc,m,q); w=np.where(w<.06,0,w)*np.where((np.abs(Pc[:,0])<m.mc[0]*1.35)&(Pc[:,1]>m.st[1]-.02),1.9,1.); I,W=field(C,Q,Nc,w,q.get("n",60000),rng); R=at(Pc,Q,I,W); must=(R[:,1]>m.st[1]-.02)&(np.abs(R[:,0])<m.mc[0]*1.35); s=np.sign(R[:,:1]); D=np.where(must[:,None],np.concatenate([s*.95,0*s-.6,0*s],1),np.concatenate([.15*s,0*s-1,0*s+.15],1)); r=at(X,Q,I,W); n=at(Nx,Q,I,W); n/=np.linalg.norm(n,axis=1)[:,None]; dens=at(w[:,None],Q,I,W)[:,0]; dens=np.where(must,1.35,dens); strands("beard",grow(r,n,B(D),q.get("len",.045)*(.55+.45*dens)*np.where(must,q.get("mlen",1.),1.),rng,k=4,lift=q.get("lift",.45),jit=.3),hairmat("beard",p.get("beardcol",p["hair"])),q.get("r",.0042),.0010)
    return dict(X=X,Q=Q,m=m,O=O,e=e)
def hands(S,ends,eye,chin):
    """how each half of the front edge is laid by hand. x=1 the left half, x=-1 the right half. The numbers: distance along the edge from the middle, places, until when held"""
    def on(x,z): # the height of the shoulder there
        ys=np.linspace(8,3.6,240); d=S(np.stack([ys*0+x,ys,ys*0+z],1)); return float(ys[np.argmax(d<.13)])
    O=[]
    for x,k in zip((1,-1),ends):
        if k!="scarf": O+=[(x*1.50,[(x*1.14,eye[1]+.66,1.05),(x*1.10,eye[1]+.44,.88)],.75,.3) if k=="back" else (x*1.46,[(x*1.2,eye[1]+.76,1.05),(x*1.20,eye[1]+.52,.86)],1.,.16)]
        if k=="front": O+=[(x*3.10,[(x*2.0,7.2,1.6),(x*1.52,on(x*1.52,.50)+.02,.50)],.85)]
        elif k=="back": O+=[(x*3.10,[(x*2.5,7.6,1.3),(x*2.1,7.4,-.3),(x*1.25,on(x*1.25,-.35)+.02,-.35)],.8),(x*8.2,[(x*3.6,5.5,1.0),(x*3.2,6.0,-1.6),(x*1.5,3.6,-2.3)],.62)]
        elif k=="over": O+=[(x*3.0,[(x*1.9,7.2,1.6),(x*1.15,on(x*1.15,.7)+.02,.7)],1.),(x*8.2,[(x*2.0,6.2,2.6),(-x*1.2,7.0,2.2),(-x*2.4,7.4,.2),(-x*1.6,4.6,-2.0)],1.)]
        elif k=="scarf": # the edge follows the oval of the face; both ends cross the neck to the other shoulder and fall behind
            top,bot=eye[1]+.74,chin[1]-.13; th=np.linspace(0,math.pi,60); X_=.80*np.sin(th)**.92; Y_=(top+bot)/2+(top-bot)/2*np.cos(th); zs=np.linspace(2.6,0,260); Z_=[]
            for a_,b_ in zip(X_,Y_): d=S(np.stack([zs*0+x*a_,zs*0+b_,zs],1)); Z_.append(zs[np.argmax(d<.115)] if (d<.115).any() else .8)
            Z_=np.convolve(np.pad(np.minimum(Z_,1.45),3,"edge"),np.ones(7)/7,"valid"); C_=np.stack([x*X_,Y_,Z_],1); L_=np.r_[0,np.cumsum(np.linalg.norm(np.diff(C_,axis=0),axis=1))]
            for f_ in np.linspace(.06,1,11): i=int(np.argmin(np.abs(L_-f_*L_[-1]))); O+=[(x*L_[i],[tuple(C_[i]+[x*.25,0,.35]),tuple(C_[i])],1.,.13)]
            E_=L_[-1]; w_=.07*(x>0); O+=[(x*(E_+.95),[(x*.9,chin[1]-.5,2.7+w_*3),(-x*.72,on(-x*.72,.72)+.10+w_,.74+w_)],1.,.3),(x*(E_+1.95),[(x*1.6,chin[1]-.9,3.2+w_*3),(-x*1.5,chin[1]-.7,2.4),(-x*1.20,on(-x*1.20,-.15)+.08+w_,-.15)],1.,.3),(x*(E_+4.6),[(x*2.4,5.0,3.6),(-x*2.4,6.2,2.9),(-x*2.8,7.2,.2),(-x*1.1,4.6,-1.9)],.8,.3)]
    return O
VIEWS=dict(front=(0,1),tq=(38,3),side=(90,2),back=(180,4),below=(0,-32),tq2=(-38,3),pose=(-24,3))
def dressed(p,x="calm",f=None):
    """everything on: head, cap, thobe, head cloth, agal"""
    import cloth as cl,dress as dr
    f=f or face(p,x); C=subdiv(B(f["O"]["calm"]),hd.F[hd.G=="body"],2)[0]; P=H(C); Q=f["Q"]; N=H(normals(C,Q)); m=f["m"]; tv,tf=dr.thobe(P,Q,N,m,p)
    if p.get('bisht') is not None: tv,tf=dr.bisht(P,Q,N,m,p,**p['bisht'])
    if p.get('shayla') is not None: dr.shayla(C,Q,(tv,tf),m,p,**p['shayla']); return f
    if not p.get("cloth"): return f
    q=dict(p["cloth"]); kind=q.pop("kind","shemagh"); colr=q.pop("col","#F3F1EC"); r=dr.Ring(P,f["e"],q); [q.pop(k,0) for k in("agal_y","agal_tilt")]; cv,cf=dr.taqiyah(P,Q,N,r); mesh("cap",B(cv),cf,mat("cap",colr if kind=="plain" else "#F5F3EE",.8,sss=.05,scale=.05)).modifiers.new("t","SOLIDIFY").thickness=.02
    key=json.dumps([p.get("cloth"),p.get("face"),p.get("age"),p.get("male")],sort_keys=True); fn=os.path.join(OUT,"drape_%s.npz"%hashlib.md5(key.encode()).hexdigest()[:8])
    S=cl.Field([(C,Q),(B(cv),cf),(B(tv),tf)]); fill=q.pop("fill",1.); q["hands"]=hands(S,q.pop("ends",("front","front")),f["e"]["c"],m.gn)
    if os.path.exists(fn): zc=np.load(fn); X,UV,Fc=zc["X"],zc["UV"],zc["F"]
    else: X,UV,Fc=cl.drape(S,(r.h,r.cz,r.top),**q); np.savez_compressed(fn,X=X,UV=UV,F=Fc)
    cl.cloth_object(X,UV,Fc,cl.clothmat("cloth",kind,col=colr)); (dr.agal(S,r) if kind!="plain" else 0); return f
def run(who,exprs=("calm",),views=("front",),res=560,samples=48,over={},dress=True,blend=False,span=4.4):
    from cast import WHO
    for x in exprs:
        clear(); scene(res,1.12,samples); p={**WHO[who],**over}; dressed(p,x) if dress else face(p,x)
        for v in views: cam(*VIEWS[v],span=span); shot(f"{who}_{x}_{v}")
        if blend: bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OUT,f"{who}_{x}.blend"),compress=True)
