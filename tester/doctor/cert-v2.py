import struct,hashlib,sys,zipfile
def cert(p):
    d=open(p,'rb').read()
    eocd=d.rfind(b'PK\x05\x06'); cd_off=struct.unpack('<I',d[eocd+16:eocd+20])[0]
    assert d[cd_off-16:cd_off]==b'APK Sig Block 42'
    size=struct.unpack('<Q',d[cd_off-24:cd_off-16])[0]; start=cd_off-size-8
    pos=start+8; end=cd_off-24
    while pos<end:
        l=struct.unpack('<Q',d[pos:pos+8])[0]; i=struct.unpack('<I',d[pos+8:pos+12])[0]
        if i in (0x7109871a,0xf05368c0):
            v=d[pos+12:pos+8+l]; p2=4; sl=struct.unpack('<I',v[p2:p2+4])[0]; sg=v[p2+4:p2+4+sl]
            sdl=struct.unpack('<I',sg[:4])[0]; sd=sg[4:4+sdl]
            q=0; dl=struct.unpack('<I',sd[q:q+4])[0]; q+=4+dl
            cl=struct.unpack('<I',sd[q:q+4])[0]; q+=4; c1=struct.unpack('<I',sd[q:q+4])[0]
            der=sd[q+4:q+4+c1]; return hashlib.sha256(der).hexdigest(), ('v2' if i==0x7109871a else 'v3')
        pos+=8+l
for f in sys.argv[1:]: print(f, *cert(f))
