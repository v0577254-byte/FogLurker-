"""Run from either active project root with the menu screenshots in run/screenshots."""
from pathlib import Path
from PIL import Image
import numpy as np
from zipfile import ZipFile

assets=Path('src/main/resources/assets/foglurker/textures/menu')
for name,size in [('winter',(2560,1024)),('mist',(1024,256))]:
    im=Image.open(assets/(name+'.png'))
    assert im.size==size
    if name=='mist':
        alpha=np.array(im)[:,:,3]
        assert not (alpha[[0,-1],:].any() or alpha[:,[0,-1]].any())
for jar in Path('build/libs').glob('FogLurker*.jar'):
    with ZipFile(jar) as z:
        for path in assets.iterdir():
            assert z.read(str(path.relative_to('src/main/resources')))==path.read_bytes(),jar
        assert not any('Showcase.class' in x or x.endswith(('.blend','.py')) for x in z.namelist())
        print(jar,'menu resources match')
shots=sorted(Path('run/screenshots').glob('foglurker_menu_*.png'))
assert len(shots)>=8
for shot in shots:
    rgb=np.array(Image.open(shot).convert('RGB')).astype(float)
    h,w,_=rgb.shape
    print(shot.name,w,h)
    if '_5_vanilla' in shot.name:
        continue
    # Both eye highlights must be clear of the widgets.
    region=rgb[int(.45*h):int(.53*h),int(.67*w):]
    lit=np.min(region,axis=2)>225
    cols=np.flatnonzero(lit.any(0))
    assert len(cols)>1 and np.diff(cols).max()>.012*h,shot
    if '_1_default' in shot.name: default=rgb
    if '_4_off' in shot.name:
        assert default.shape==rgb.shape
        delta=np.abs(default-rgb)[int(.58*h):int(.84*h),int(.76*w):].mean()
        print('Mean lower-right RGB change with fog',round(delta,2))
        assert delta>1
