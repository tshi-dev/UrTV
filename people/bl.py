"""Blender side: meshes, light, camera. Blender axes: X = x, Y = -z, Z = y of head.py"""
import bpy,numpy as np,math,sys,os,mathutils
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
OUT=os.environ.get("OUT",os.path.join(os.getcwd(),"out")); os.makedirs(OUT,exist_ok=True)
B=lambda V:np.stack([V[:,0],-V[:,2],V[:,1]],1); H=lambda V:np.stack([V[:,0],V[:,2],-V[:,1]],1)
def lin(h): 
    c=np.array([int(h[i:i+2],16)/255 for i in(1,3,5)]); return np.where(c<=.04045,c/12.92,((c+.055)/1.055)**2.4)
def clear():
    bpy.ops.wm.read_factory_settings(use_empty=True)
def mesh(name,V,F,mat=None,smooth=True,keys=None):
    m=bpy.data.meshes.new(name); m.from_pydata(V.tolist(),[],[[int(i) for i in f if i>=0] for f in F]); m.update()
    if smooth: m.polygons.foreach_set("use_smooth",[True]*len(m.polygons))
    o=bpy.data.objects.new(name,m); bpy.context.scene.collection.objects.link(o)
    if mat: m.materials.append(mat)
    if keys:
        o.shape_key_add(name="calm")
        for k,W in keys.items():
            s=o.shape_key_add(name=k); s.data.foreach_set("co",W.astype("f4").ravel()); s.value=0
    return o
def attr(o,name,A,kind="FLOAT_COLOR"):
    a=o.data.attributes.new(name,kind,"POINT"); k={"FLOAT_COLOR":"color","FLOAT":"value","FLOAT_VECTOR":"vector"}[kind]
    if kind=="FLOAT_COLOR" and A.shape[1]==3: A=np.concatenate([A,np.ones((len(A),1))],1)
    a.data.foreach_set(k,A.astype("f4").ravel())
def subdiv(V,F,lv):
    """dense copy: vertices, faces (n,4)"""
    o=mesh("tmp",V,F); s=o.modifiers.new("s","SUBSURF"); s.levels=lv; s.render_levels=lv; s.boundary_smooth="ALL"; bpy.context.view_layer.update(); e=o.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh()
    W=np.zeros(len(e.vertices)*3,"f4"); e.vertices.foreach_get("co",W); L=np.zeros(len(e.loops),"i4"); e.loops.foreach_get("vertex_index",L); W=W.reshape(-1,3).astype(float); Q=L.reshape(-1,4).copy(); bpy.data.objects.remove(o); return W,Q
def normals(V,Q):
    n=np.cross(V[Q[:,2]]-V[Q[:,0]],V[Q[:,3]]-V[Q[:,1]]); N=np.zeros_like(V)
    for i in range(4): np.add.at(N,Q[:,i],n)
    return N/(np.linalg.norm(N,axis=1)[:,None]+1e-12)
def mat(name,col=None,rough=.5,sss=0,sheen=0,coat=0,attrname=None,spec=.5,radius=(1,.35,.2),scale=.06,bump=None):
    m=bpy.data.materials.new(name); m.use_nodes=True; T=m.node_tree; b=T.nodes["Principled BSDF"]; I=b.inputs; I["Roughness"].default_value=rough; I["Specular IOR Level"].default_value=spec
    if col is not None: I["Base Color"].default_value=(*(lin(col) if isinstance(col,str) else col),1)
    if attrname: a=T.nodes.new("ShaderNodeAttribute"); a.attribute_name=attrname; T.links.new(a.outputs["Color"],I["Base Color"])
    if sss: I["Subsurface Weight"].default_value=sss; I["Subsurface Radius"].default_value=radius; I["Subsurface Scale"].default_value=scale
    if sheen: I["Sheen Weight"].default_value=sheen; I["Sheen Roughness"].default_value=.4
    if coat: I["Coat Weight"].default_value=coat; I["Coat Roughness"].default_value=.04
    return m
def light(loc,size,power,col,at):
    l=bpy.data.lights.new("l","AREA"); l.size=size; l.energy=power; l.color=lin(col); o=bpy.data.objects.new("l",l); bpy.context.scene.collection.objects.link(o); o.location=loc; o.rotation_euler=(mathutils.Vector(at)-mathutils.Vector(loc)).to_track_quat("-Z","Y").to_euler()
def scene(res=560,ratio=1.12,samples=48,bg=None,key=1.):
    s=bpy.context.scene; s.render.engine="CYCLES"; s.cycles.samples=samples; s.cycles.use_denoising=True; s.cycles.max_bounces=6; s.render.resolution_x=res; s.render.resolution_y=int(res*ratio); s.render.film_transparent=True
    s.view_settings.view_transform="AgX"; s.view_settings.look="AgX - Medium High Contrast"
    w=bpy.data.worlds.new("w"); s.world=w; w.use_nodes=True; g=w.node_tree.nodes["Background"]; g.inputs[0].default_value=(*lin("#F6EDE0"),1); g.inputs[1].default_value=.55
    at=(0,-.8,8.0); light((-6,-9.5,14.5),6.5,1750*key,"#FFF0DC",at); light((9,-7,8),8,330*key,"#E4ECFF",at); light((5.5,8.5,13),4,1300*key,"#FFE6C4",at); light((-7,7,10),4,500*key,"#FFFFFF",at)
def cam(yaw,pitch=0,span=4.4,at=(0,-.4,7.75),dist=26.):
    s=bpy.context.scene; c=bpy.data.cameras.new("c"); o=bpy.data.objects.new("c",c); s.collection.objects.link(o); a,p=math.radians(yaw),math.radians(pitch); at=mathutils.Vector(at)
    o.location=at+mathutils.Vector((math.sin(a)*math.cos(p),-math.cos(a)*math.cos(p),math.sin(p)))*dist; o.rotation_euler=(at-o.location).to_track_quat("-Z","Y").to_euler(); r=s.render.resolution_y/s.render.resolution_x; c.sensor_width=36; c.lens=36*dist/span; s.camera=o
def shot(name): s=bpy.context.scene; s.render.filepath=os.path.join(OUT,name+".png"); bpy.ops.render.render(write_still=True); print("shot",name,flush=True)
def ball(name,c,r,mt,seg=48):
    """an eyeball looking along -Y, with a slight cornea; c in head.py axes"""
    u=np.linspace(0,math.pi,seg//2+1); v=np.linspace(0,2*math.pi,seg,endpoint=False); P=[]; 
    for a in u:
        k=r*(1+.045*math.exp(-(a/.42)**4)); P+=[(k*math.sin(a)*math.cos(b),-k*math.cos(a),k*math.sin(a)*math.sin(b)) for b in v]
    F=[(i*seg+j,i*seg+(j+1)%seg,(i+1)*seg+(j+1)%seg,(i+1)*seg+j) for i in range(seg//2) for j in range(seg)]
    o=mesh(name,np.array(P),F,mt); o.location=(c[0],-c[2],c[1]); return o
