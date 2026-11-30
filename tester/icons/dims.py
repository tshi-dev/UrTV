import zipfile,sys,cv2,numpy as np,collections
for f in sys.argv[1:]:
    z=zipfile.ZipFile(f); out=collections.defaultdict(list)
    for n in z.namelist():
        if n.startswith('res/') and n.lower().endswith(('.png','.webp','.jpg')):
            im=cv2.imdecode(np.frombuffer(z.read(n),np.uint8),-1)
            if im is None: continue
            h,w=im.shape[:2]
            if max(h,w)<=1100: out[(w,h)].append(n)
    print('==',f.replace(chr(92),'/').split('/')[-1])
    for (w,h),ns in sorted(out.items()):
        if w==h and w<=256 or abs(w/h-16/9)<0.02 and w>=160: print(f'  {w}x{h} x{len(ns)}', ns[:2])
