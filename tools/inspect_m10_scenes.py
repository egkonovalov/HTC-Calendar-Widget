#!/usr/bin/env python3
"""Forensic inventory of HTC Fusion M10 scene containers (read-only)."""
import collections, hashlib, math, struct, sys, zipfile
from pathlib import Path

SCENES = [
 "assets/scenes/qhd/Agenda_Header_ListItem.m10",
 "assets/scenes/qhd/Agenda_ListItem.m10",
 "assets/scenes/qhd/port/Calendar_4x4_ListView.m10",
 "assets/scenes/qhd/port/Calendar_4x4_ListItem.m10",
 "assets/scenes/qhd/port/Calendar_Grid_ListItem.m10",
 "assets/scenes/qhd/port/Calendar_4x1.m10",
 "assets/scenes/qhd/port/Agenda_ListView.m10",
]
def inspect(name, data):
 print("\\n=== %s ===" % name)
 print("size=%d sha256=%s" % (len(data), hashlib.sha256(data).hexdigest()))
 print("header[0:64]="+data[:64].hex(" "))
 if len(data)>=16:
  print("u32le[0:64]="+ " ".join("%08x"%struct.unpack_from("<I",data,i)[0] for i in range(0,min(64,len(data)-3),4)))
  size_word=struct.unpack_from("<I",data,8)[0]
  encoded_payload_size=size_word>>4
  print("size_word=0x%08x low_nibble=%d encoded_payload_size=%d actual_payload_size=%d size_relation_ok=%s" % (size_word,size_word&0xf,encoded_payload_size,len(data)-16,encoded_payload_size==len(data)-16))
 print("entropy=%.4f bits/byte"%(-sum((n/len(data))*math.log2(n/len(data)) for n in collections.Counter(data).values())))
 # Printable runs, retaining offsets for object/resource name discovery.
 runs=[]; start=None
 for i,b in enumerate(data):
  if 32<=b<127:
   if start is None:start=i
  elif start is not None:
   if i-start>=3:runs.append((start,data[start:i].decode("ascii","replace")))
   start=None
 if start is not None and len(data)-start>=3:runs.append((start,data[start:].decode("ascii","replace")))
 print("ascii-runs:",runs[:160])
 # Candidate embedded signatures and aligned 32-bit length/offset values.
 sigs=[b"PNG",b"\x89PNG",b"JPEG",b"JFIF",b"\xff\xd8\xff",b" DDS ",b"DXT",b"ETC",b"PK\x03\x04",b"zlib",b"\x78\x9c",b"\x78\xda"]
 found=[]
 for sig in sigs:
  p=0
  while True:
   p=data.find(sig,p)
   if p<0:break
   found.append((p,sig.hex(),sig.decode("latin1","replace")))
   p+=1
 print("embedded-signatures:",found[:100])
 # Byte histogram top values; useful for spotting padding/record boundaries.
 print("common-bytes:",collections.Counter(data).most_common(16))

def main():
 apk=Path(sys.argv[1] if len(sys.argv)>1 else "original/htccalendarwidgets3d.apk")
 with zipfile.ZipFile(apk) as z:
  names=set(z.namelist())
  for n in SCENES:
   if n not in names: print("MISSING",n);continue
   inspect(n,z.read(n))
if __name__=="__main__":main()
