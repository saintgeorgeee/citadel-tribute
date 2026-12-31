import sys,pathlib,struct,io,zlib,nbtlib,numpy as np,collections,json,zipfile
from pathlib import Path
src=Path(sys.argv[1])
dst=Path('src/main/resources/stage')
dst.mkdir(exist_ok=True)
sections=[]; signs=[]; counts=collections.Counter()
for f in (src/'saves/Citadel/region').glob('*.mca'):
 data=f.read_bytes()
 rx,rz=map(int,f.name.split('.')[1:3])
 for i in range(1024):
  x=rx*32+i%32;z=rz*32+i//32
  if abs(x+1723)>6 or abs(z-848)>6:continue
  off=int.from_bytes(data[4*i:4*i+3],'big')*4096
  if not off:continue
  assert data[off+4]==2
  c=nbtlib.File.parse(io.BytesIO(zlib.decompress(data[off+5:off+4+int.from_bytes(data[off:off+4],'big')])))
  for e in c['block_entities']:
   if 'front_text' in e:
    signs.append(e)
  for s in c['sections']:
   if 'block_states' not in s:continue
   p=s['block_states'];pal=p['palette']
   if len(pal)==1 and pal[0]['Name']=='minecraft:air':continue
   bits=max(4,(len(pal)-1).bit_length()); n=64//bits
   ids=((np.array(p['data'],dtype=np.int64).view(np.uint64)[:,None]>>np.arange(0,n*bits,bits,dtype=np.uint64))&((1<<bits)-1)).flatten()[:4096] if len(pal)>1 else np.zeros(4096,dtype=np.int64)
   for a,b in zip(pal,np.bincount(ids.astype(int))):counts[str(a['Name'])[10:]]+=int(b)
   sections.append((x,int(s['Y']),z,pal,ids))
print(len(sections),len(signs),counts.most_common(24));print(str(signs[:1])[:700])
with (dst/'map.bin').open('wb') as out:
 def num(v):out.write(struct.pack('>i',v))
 def txt(t):
  b=t.encode();num(len(b));out.write(b)
 num(len(sections))
 for x,y,z,pal,ids in sections:
  num(x);num(y);num(z);num(len(pal))
  for a in pal:
   txt(a['Name']);props=a.get('Properties',{});num(len(props))
   for k,v in props.items():txt(k);txt(v)
  out.write(ids.astype('>u2').tobytes())
 num(len(signs))
 for e in signs:
  for k in 'xyz':num(e[k])
  for side in ['front_text','back_text']:
   txt(e[side].get('color','black'));num(e[side].get('has_glowing_text',0))
   for m in e[side]['messages']:txt(m)
with zipfile.ZipFile(dst/'show.zip','w',zipfile.ZIP_DEFLATED) as z:
 root=Path('../config')
 for pat in ['*.csv','show.properties','cameras/*.csv','takes/*.csv']:
  for f in root.glob(pat):
   if '-' in f.name and f.parent.name=='takes':continue
   z.write(f,f.relative_to(root))
   if f.parent.name=='takes':
    key=f.open().readline().strip().split('#')[-1]
    for g in f.parent.glob(key+'-*.item'):z.write(g,g.relative_to(root))
 for f in (src/'cov-skins').glob('*.*'):
  if f.suffix in ['.png','.txt']:z.write(f,'skins/'+f.name)
