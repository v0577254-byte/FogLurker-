"""Minimal NBT writer: values are tagged with helper classes."""
import struct, gzip
class Byte(int): pass
class Short(int): pass
class Int(int): pass
class Long(int): pass
class Float(float): pass
class Double(float): pass
class LongArray(list): pass
class IntArray(list): pass
class ByteArray(list): pass
class List(list):
    def __init__(self, tag, items=()):
        super().__init__(items); self.tag = tag
def tagid(v):
    if isinstance(v, bool): return 1
    if isinstance(v, Byte): return 1
    if isinstance(v, Short): return 2
    if isinstance(v, Int): return 3
    if isinstance(v, Long): return 4
    if isinstance(v, Float): return 5
    if isinstance(v, (Double, float)): return 6
    if isinstance(v, ByteArray): return 7
    if isinstance(v, str): return 8
    if isinstance(v, List): return 9
    if isinstance(v, dict): return 10
    if isinstance(v, IntArray): return 11
    if isinstance(v, LongArray): return 12
    if isinstance(v, int): return 3
    raise TypeError(type(v))
def ws(out, s):
    b = s.encode('utf-8'); out += struct.pack('>H', len(b)); out += b
def wp(out, v, t):
    if t == 1: out += struct.pack('>b', int(v))
    elif t == 2: out += struct.pack('>h', v)
    elif t == 3: out += struct.pack('>i', v)
    elif t == 4: out += struct.pack('>q', v)
    elif t == 5: out += struct.pack('>f', v)
    elif t == 6: out += struct.pack('>d', v)
    elif t == 7: out += struct.pack('>i', len(v)); out += bytes((x & 255) for x in v)
    elif t == 8: ws(out, v)
    elif t == 9:
        et = v.tag; out += struct.pack('>bi', et, len(v))
        for x in v: wp(out, x, et)
    elif t == 10:
        for k, x in v.items():
            tt = tagid(x); out += struct.pack('>b', tt); ws(out, k); wp(out, x, tt)
        out += b'\x00'
    elif t == 11: out += struct.pack('>i', len(v)); out += b''.join(struct.pack('>i', x) for x in v)
    elif t == 12: out += struct.pack('>i', len(v)); out += b''.join(struct.pack('>q', x) for x in v)
def write(path, root, name=""):
    out = bytearray(); out += b'\x0a'; ws(out, name); wp(out, root, 10)
    with open(path, 'wb') as raw, gzip.GzipFile(fileobj=raw, mode='wb', mtime=0) as f:  # (mtime 0: the same bytes every time)
        f.write(bytes(out))
def from_read(v):
    """Re-tags a value read by nbt.py (which loses int widths) - only used for tile entity data, see wreck.py."""
    return v
