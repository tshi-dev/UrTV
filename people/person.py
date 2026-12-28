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
    ax=np.abs(P[:,0]); x0,x1=q.get("in",.085),q.get("out",.74); t=(ax-x0)/(x1-x0); u=np.clip(t,0,1); c=m.c[1]+m.r*q.get("up",1.12)-q.get("inner",.015)*(1-u)**2+q.get("arch",.035)*np.sin(u*math.pi*.78)-q.get("tail",.09)*np.clip(u-.6,0,1)*2; h=q.get("thick",.062)*(1-.52*u**2.2); return t,c,h
def browmask(P,m,q):
    t,c,h=browline(P,m,q); return sm(-.06,.36,t)*(1-sm(.9,1.04,t))*np.clip(1.25-((P[:,1]-c)/h)**2,0,1)*(P[:,2]>m.c[2]-.1)
def beardmask(P,N,m,q):
    """where the beard grows on the calm face: follows the jaw, thin at its upper edge"""
    ax=np.abs(P[:,0]); y=P[:,1]; f=q.get("soft",.07); mx=m.mc[0]; x0=mx*1.05; t=np.clip((ax-x0)/(.90-x0),0,1); top=m.mc[1]+q.get('join',.045)+(m.c[1]+.05-m.mc[1]-.045)*t**1.9+q.get("cheek",0)*np.sin(t*math.pi)
    cy=(m.st[1]+m.lb[1])/2+.01; ry=cy-m.lb[1]+.105; bare=np.hypot(ax/(mx*1.17),(y-cy)/ry); out=sig((bare-1)*.22/.022) # the free skin round the mouth is an oval, not a box
    soul=np.exp(-(ax/(.032+.22*np.clip(m.lb[1]-.02-y,0,.2)))**2)*sig((m.lb[1]-.022-y)/.010)*sig((y-m.lb[1]+.17)/.02)*.9*q.get("chin",1.)
    side=sig((top-y)/f)*out*sig((ax-mx*.98)/.03); chin=sig((cy-.05-y)/.03)*out*sig((mx*1.25-ax)/.05)*q.get("chin",1.)
    if q.get("goatee"): g=sig((1-np.hypot(ax/(mx*(1.78-.95*np.clip(m.lb[1]-y,0,.45))),(y-(m.st[1]-.17))/np.where(y>m.st[1]-.17,.36,.60)))*.3/.035); side=side*g; chin=chin*g
    ut=m.sn[1]-.012-.11*np.clip(ax/(mx*1.25),0,1)**1.6; must=sig((ut-y)/.016)*sig((y-m.lt[1]+.05*np.clip(ax/mx,0,1.2)**2-.006)/.01)*sig((mx*1.24-ax)/.045)*(1-.14*np.exp(-(ax/.020)**2))*q.get("must",1.); drop=0*ax
    B=1-(1-side)*(1-chin)*(1-np.clip(must,0,1))*(1-np.clip(soul,0,1))*(1-drop); B*=(1-lips(P,m,.01))*sm(.66,.98,P[:,2]+.42*np.clip(m.mc[1]-y,0,.5))*(1-sm(.93,.97,ax)*(y>m.sn[1]-.25)); under=sm(-.02+q.get("under",0),.20+q.get("under",0),m.gn[1]-y+.55*np.clip(m.gn[2]-.25-P[:,2],0,9)*.35); return B*(1-under)*sm(-.90,-.35,N[:,1])
def field(V,Q,N,w,n,rng):
    a,b,c,d=[V[Q[:,i]] for i in range(4)]; A=np.linalg.norm(np.cross(c-a,d-b),axis=1)*w[Q].mean(1); I=rng.choice(len(Q),n,p=A/A.sum()); u,v=rng.random((2,n,1)); W=np.concatenate([(1-u)*(1-v),u*(1-v),u*v,(1-u)*v],1); return I,W
at=lambda X,Q,I,W:np.einsum("nij,ni->nj",X[Q[I]],W)
def strands(name,P,mt,r0,r1=None,by=None):
    n,k,_=P.shape; c=bpy.data.hair_curves.new(name); c.add_curves([k]*n); c.points.foreach_set("position",P.astype("f4").ravel()); t=np.linspace(0,1,k); r=r0*(1-t)+(r0*.3 if r1 is None else r1)*t; c.points.foreach_set("radius",(np.tile(r,n)*(1 if by is None else np.repeat(by,k))).astype("f4")); c.materials.append(mt); o=bpy.data.objects.new(name,c); bpy.context.scene.collection.objects.link(o); return o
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
def teeth(V,m,V1,mt,low=True,p_show=.095):
    """two smooth rows on a curve behind the lips"""
    O=[]
    for up in ((1,0) if low else (1,)):
        d=np.zeros(3) if up else (V1[2392]-V[2392])*[0,1,1]; a=np.linspace(-1.25,1.25,97); w=m.mc[0]*(.98 if up else .9); z0=min(m.st[2],m.mc[2]+.2)-.035-(0 if up else .03); dep=.34; x=w*np.sin(a); zz=z0-dep*(1-np.cos(a)); scal=.012*np.abs(np.sin(a*5.2+ (0 if up else .3)))**.5
        y0=(V1[474][1]-p_show) if up else m.st[1]-.055; y1=y0+(.17 if up else -.14); R=[]; J=np.linspace(0,1,7)
        for j in J: b=.022*math.sin(j*math.pi*.9+.15); R.append(np.stack([x*(1+b*.2),np.full_like(x,y0+(y1-y0)*j)+((.075 if up else .05)*(x/w)**2+(scal-.012)*(-1 if up else 1)*.5*(j<.2)),zz+b-(1-scal/.012)*.010],1)+d)
        P=np.concatenate(R); n=len(a); O.append(mesh("teeth",B(P),[(i*n+j,i*n+j+1,(i+1)*n+j+1,(i+1)*n+j) for i in range(6) for j in range(n-1)],mt))
    d=(V1[2392]-V[2392])[1]; t=ball('tongue',np.array([0,m.st[1]-.20+d*.75,m.st[2]-.30]),.15,mat('tongue','#A5524A',.4,sss=.2,scale=.05)); t.scale=(1.35,1.3,.75); return O
def skin(P,N,m,p):
    b,r,l=[lin(h) for h in SKIN[p.get("skin","tan")]]; C=np.tile(b,(len(P),1)); mix=lambda C,c,w:C+(np.array(c)-C)*w[:,None]; ax=np.abs(P[:,0]); G=lambda x,y,sx,sy:np.exp(-((ax-x)/sx)**2-((P[:,1]-y)/sy)**2)*(P[:,2]>.6)
    C=mix(C,r,.34*G(.46,m.sn[1]+.12,.22,.20)); C=mix(C,r,.42*G(0,m.tip[1],.15,.13)); C=mix(C,r,.35*np.clip((ax-.78)/.1,0,1)*(P[:,1]>m.sn[1]-.2)); C=mix(C,b*.66,p.get('lidshade',.26)*np.exp(-(np.abs(np.linalg.norm((P-m.c*np.stack([np.sign(P[:,0]),P[:,0]*0+1,P[:,0]*0+1],1))[:,:2]*[1,1.2],axis=1)-m.r*1.02)/.07)**2)*(P[:,2]>m.c[2]))
    if p.get("beard"): C=mix(C,lin(p["hair"])*.6+b*.12,p["beard"].get("tint",.55)*beardmask(P,N,m,p["beard"]))
    C=mix(C,lin(p["hair"])*.7+b*.2,.55*browmask(P,m,p.get("brow",{}))); C=mix(C,l*p.get("lipk",1.),.72*lips(P,m)); C=mix(C,lin("#4A1712"),sm(.03,.12,m.mc[2]+.13-P[:,2])*(ax<m.mc[0]*1.25)*(np.abs(P[:,1]-m.st[1])<.5)*(np.abs(P[:,2]-.95)<.42)*(P[:,1]>m.gn[1]+.1)*inside(P,m)); return C
def inside(P,m): return (P[:,2]<m.mc[2]+.05)*(np.abs(P[:,0])<m.mc[0]*1.35)*1.
def lash(X,Q,e,p,rng):
    """short lashes along the edge of the upper lid, found by looking out from the middle of the eye"""
    from mathutils.bvhtree import BVHTree
    c=B(e["c"][None])[0]; near=(np.abs(X[:,0]-c[0])<.5)&(np.abs(X[:,2]-c[2])<.5)&(X[:,1]<c[1]+.05); q=Q[near[Q].all(1)]; T=BVHTree.FromPolygons(X.tolist(),q.tolist()); o=mathutils.Vector(c); r=e["r"]; A=[];E=[];DD=[]
    for az in np.radians(np.linspace(-58,62,60)):
        for el in np.radians(np.arange(-6,70,1.5)):
            d=mathutils.Vector((math.sin(az)*math.cos(el),-math.cos(az)*math.cos(el),math.sin(el))); h=T.ray_cast(o,d,r*1.6)
            if h[0] is not None and h[3]>r*.95: A.append(az);E.append(el);DD.append(h[3]);break
    if len(A)<9: return print("lashes: no edge found")
    k=np.polyfit(A,E,5); kd=np.polyfit(A,DD,4); q=p.get("lash",dict(n=90,len=.018,r=.0020)); n=q["n"]; a=np.sort(rng.uniform(min(A),max(A),n)); el=np.polyval(k,a); dr=lambda a,e_:np.stack([np.sin(a)*np.cos(e_),-np.cos(a)*np.cos(e_),np.sin(e_)],1); P=c+dr(a,el-.01)*(np.polyval(kd,a)+.012)[:,None]; L=q["len"]*(.6+.6*np.clip(a+.35,0,1))[:,None]; S=[]
    for t in np.linspace(0,1,5): S.append(P+L*(dr(a+.28*(a+.1),el*0+.05)*t+np.array([0,0,1.])*(1.0*t*t-.05*t)))
    S=np.stack(S,1); M=S.copy(); M[:,:,0]*=-1; strands("lashes",np.concatenate([S,M]),hairmat("lash","#120C09"),q["r"],.0006)
def face(p,x="calm",sub=2):
    """makes the head for one expression; gives back what cloth and dress need"""
    rng=np.random.default_rng(p.get("seed",3)); O,e,N0=hd.build(p,{"calm",x}); fb=hd.F[hd.G=="body"]; C,Q=subdiv(B(O["calm"]),fb,sub); X=subdiv(B(O[x]),fb,sub)[0] if x!="calm" else C; m=Marks(O["calm"],e); Pc=H(C); Nc=H(normals(C,Q)); Nx=normals(X,Q)
    sk=mat("skin",rough=.46,sss=.22,attrname="col",scale=.11,spec=.42); o=mesh("head",X,Q,sk); attr(o,"col",skin(Pc,Nc,m,p))
    em=eyemat(p); gx,gy=p.get("look",(0,0))
    for s in(1,-1):
        o=ball("eye",e["c"]*[s,1,1],e["r"],em); o.rotation_euler=(gy,0,gx)
    if x!="calm" or 1: teeth(O["calm"],m,O[x],mat("teeth","#E6DCCD",.3,sss=.1,scale=.03))
    lash(X,Q,e,p,rng)
    hm=hairmat("hair",p["hair"]); q=p.get("brow",{}); w=browmask(Pc,m,q); I,W=field(C,Q,Nc,w,q.get("n",2600),rng); R=at(Pc,Q,I,W); t,c,h=browline(R,m,q); s=np.sign(R[:,:1]); u=np.clip(1-t*2.6,0,1)[:,None]; v=((R[:,1]-c)/h)[:,None]; D=np.concatenate([s*(1-.5*u),.55*u+.10-.30*v-.35*np.clip(t[:,None]-.55,0,1),0*s-.15],1); r=at(X,Q,I,W); n=at(Nx,Q,I,W); n/=np.linalg.norm(n,axis=1)[:,None]; strands("brows",grow(r,n,B(D),q.get("len",.085),rng,lift=.18,jit=.07),hm,.0036,.0008)
    if p.get("beard"):
        q=p["beard"]; w=beardmask(Pc,Nc,m,q); w=np.where(w<.03,0,w**1.15)*np.where((np.abs(Pc[:,0])<m.mc[0]*1.35)&(Pc[:,1]>m.st[1]-.02),1.9,1.); I,W=field(C,Q,Nc,w,q.get("n",60000),rng); R=at(Pc,Q,I,W); must=(R[:,1]>m.st[1]-.02)&(np.abs(R[:,0])<m.mc[0]*1.35); s=np.sign(R[:,:1]); D=np.where(must[:,None],np.concatenate([s*.95,0*s-.6,0*s],1),np.concatenate([.15*s,0*s-1,0*s+.15],1)); r=at(X,Q,I,W); n=at(Nx,Q,I,W); n/=np.linalg.norm(n,axis=1)[:,None]; dens=at(w[:,None],Q,I,W)[:,0]; dens=np.where(must,1.35,dens); strands("beard",grow(r,n,B(D),q.get("len",.045)*(.25+.75*np.clip(dens,0,1))*np.where(must,q.get("mlen",1.),1.),rng,k=4,lift=q.get("lift",.45),jit=.3),hairmat("beard",p.get("beardcol",p["hair"])),q.get("r",.0042),.0010,by=.45+.55*np.clip(dens*1.4,0,1))
    return dict(X=X,Q=Q,m=m,O=O,e=e)
# where an end is laid by hand: the place along the front edge that is taken, then the way it goes (left side; the right side is mirrored)
ENDS=dict(front=None,wrap=(3.9,[(.9,6.9,2.3),(-.35,7.0,1.8),(-1.1,6.95,1.1),(-1.7,6.7,-.3),(-1.6,6.3,-1.0)],1),near=(3.5,[(1.0,7.0,1.9),(.2,6.75,2.0),(-.30,6.55,1.85)],1),back=(5.2,[(2.4,6.6,1.6),(2.5,7.3,-.2),(1.5,6.2,-1.7)]),over=(6.2,[(1.6,6.4,2.7),(-1.4,6.9,2.3),(-2.5,7.3,.1),(-1.6,5.2,-1.9)]))
VIEWS=dict(front=(0,1),tq=(38,3),side=(90,2),back=(180,4),below=(0,-32),tq2=(-38,3),pose=(-24,3))
def dressed(p,x="calm",f=None):
    """everything on: head, cap, thobe, head cloth, agal"""
    import cloth as cl,dress as dr
    f=f or face(p,x); C=subdiv(B(f["O"]["calm"]),hd.F[hd.G=="body"],2)[0]; P=H(C); Q=f["Q"]; N=H(normals(C,Q)); m=f["m"]; tv,tf=dr.thobe(P,Q,N,m,p); dr.under(p,m)
    if p.get('bisht') is not None: dr.bisht(P,Q,N,m,p,**p['bisht']); tv=tv+H(normals(B(tv),tf))*.22 # the cloth lies on this closed form, not on the open cloak
    if p.get("wear"): return worn(p,x,f,(C,Q),(tv,tf),P,N,m)
    if not p.get("cloth"): return f
    q=dict(p["cloth"]); kind=q.pop("kind","shemagh"); colr=q.pop("col","#F3F1EC"); r=dr.Ring(P,f["e"],q); [q.pop(k,0) for k in("agal_y","agal_tilt")]; cv,cf=dr.taqiyah(P,Q,N,r); mesh("cap",B(cv),cf,mat("cap",q.pop("cap",colr) if kind=="plain" else "#F5F3EE",.8,sss=.05,scale=.05)).modifiers.new("t","SOLIDIFY").thickness=.02
    key=json.dumps([p.get("cloth"),p.get("face"),p.get("age"),p.get("male")],sort_keys=True); fn=os.path.join(OUT,"drape_%s.npz"%hashlib.md5(key.encode()).hexdigest()[:8])
    S=cl.Field([(C,Q),(B(cv),cf),(B(tv),tf)]); q["ends"]=[ENDS[k] for k in q.pop("ends",("front","front"))]; hem=q.pop("hem",None)
    if os.path.exists(fn): zc=np.load(fn); X,UV,Fc=zc["X"],zc["UV"],zc["F"]
    else: X,UV,Fc=cl.hang(S,(r.h,r.cz,r.top),**q); np.savez_compressed(fn,X=X,UV=UV,F=Fc)
    cl.cloth_object(X,UV,Fc,cl.clothmat("cloth",kind,col=colr),hem=hem or (colr if kind!="shemagh" else "#D9B4AF")); (dr.agal(S,r) if kind!="plain" else 0); return f
def worn(p,x,f,head,robe,P,N,m):
    """cloth laid by the real solver"""
    import cloth as cl,dress as dr,wear,sim
    q=dict(p["wear"]); what=q.pop("what"); col=q.pop("col","#F3F1EC"); C,Q=head; r=dr.Ring(P,f["e"],dict(agal_y=q.pop("agal_y",1.08),agal_tilt=q.pop("agal_tilt",.26))); cv,cf=dr.taqiyah(P,Q,N,r,off=.02); mesh("cap",B(cv),cf,mat("cap",col if what=="hijab" else "#F5F3EE",.85)); S=cl.Field([(C,Q),(B(cv),cf),(B(robe[0]),robe[1])])
    fn=os.path.join(OUT,"worn_%s.npz"%hashlib.md5(json.dumps([p.get("wear"),p.get("face"),p.get("goal")],sort_keys=True).encode()).hexdigest()[:8]); ST={}
    snap=lambda n,X,F:ST.__setitem__(n,X.copy()); g=wear.shemagh(S,r,snap=snap,**q) if what=="shemagh" else wear.hijab(S,r,m.gn,f['e']['c'],snap=snap,**q); np.savez_compressed(fn,F=g[2],UV=g[1],**ST)
    mt=cl.squaremat(q.get("side",9.5)) if what=="shemagh" else cl.clothmat("cloth","plain",col=col); o=cl.cloth_object(g[0],g[1],g[2],mt,hem="#EADAD3" if what=="shemagh" else col,even=1 if what=="shemagh" else 3)
    if what=="shemagh":
        am=mat("agal","#0D0C0C",.95,sheen=.05,spec=.12)
        for R in g[3]: v,ff=wear.tube(R,q.get("c",.060)*1.04,40,twist=46,amp=.05); mesh("agal",B(v),ff,am)
    if p.get("steps"): # small pictures of every step
        s=bpy.context.scene; rx,ry=s.render.resolution_x,s.render.resolution_y; s.render.resolution_x,s.render.resolution_y=260,291
        o.hide_render=True
        for n,X in ST.items():
            t=mesh("t",B(X),g[2],mt); t.data.uv_layers.new(name="uv")
            for v in("front","side"): cam(*VIEWS[v],span=6.4); shot("step_%s_%s"%(n,v))
            bpy.data.objects.remove(t)
        o.hide_render=False; s.render.resolution_x,s.render.resolution_y=rx,ry
    return f
def run(who,exprs=("calm",),views=("front",),res=560,samples=48,over={},dress=True,blend=False,span=4.4):
    from cast import WHO
    for x in exprs:
        clear(); scene(res,1.12,samples); p={**WHO[who],**over}; dressed(p,x) if dress else face(p,x)
        for v in views: cam(*VIEWS[v],span=span,**({"at":(0,-.4,8.35)} if v=="below" else {"at":(0,-.4,7.55)} if p.get('wear') else {})); shot(f"{who}_{x}_{v}")
        if blend: bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OUT,f"{who}_{x}.blend"),compress=True)
