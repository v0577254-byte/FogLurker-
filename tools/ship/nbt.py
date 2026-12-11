"""NBT reader that keeps tag types (as the nbtw classes), so data can be written back unchanged."""
import gzip, struct, importlib.util
_spec = importlib.util.spec_from_file_location("nbtw", __file__.replace("nbt.py", "nbtw.py"))
W = importlib.util.module_from_spec(_spec); _spec.loader.exec_module(W)
def rd(f):
    data = gzip.open(f).read(); p = [0]
    def u(fmt):
        v = struct.unpack_from('>' + fmt, data, p[0]); p[0] += struct.calcsize('>' + fmt); return v[0]
    def s():
        n = u('H'); v = data[p[0]:p[0] + n].decode('utf-8', 'replace'); p[0] += n; return v
    def pay(t):
        if t == 1: return W.Byte(u('b'))
        if t == 2: return W.Short(u('h'))
        if t == 3: return W.Int(u('i'))
        if t == 4: return W.Long(u('q'))
        if t == 5: return W.Float(u('f'))
        if t == 6: return W.Double(u('d'))
        if t == 7:
            n = u('i'); v = data[p[0]:p[0] + n]; p[0] += n; return W.ByteArray(struct.unpack('>%db' % n, v))
        if t == 8: return s()
        if t == 9:
            et = u('b'); n = u('i'); return W.List(et, [pay(et) for _ in range(n)])
        if t == 10:
            d = {}
            while True:
                tt = u('b')
                if tt == 0: return d
                k = s(); d[k] = pay(tt)
        if t == 11:
            n = u('i'); return W.IntArray([u('i') for _ in range(n)])
        if t == 12:
            n = u('i'); return W.LongArray([u('q') for _ in range(n)])
        raise ValueError(t)
    t = u('b'); s(); return pay(t)
