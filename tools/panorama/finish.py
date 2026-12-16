"""Depth grade the Cycles render and generate seamless, soft fog."""
import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter, zoom
rng=np.random.default_rng(20261224)
im=np.array(Image.open('light.png').convert('RGB'),float)
d=np.load('depth.npy')
h,w=d.shape
y,x=np.mgrid[:h,:w]/h
x-=w/h*.713
def field(a,b,H=h,W=w):
    return zoom(rng.normal(size=(a,b)),(H/a,W/b),order=3)
def blur(a,k):return gaussian_filter(a,(k,k,0))
high=np.maximum(im-158,0)
im=blur(im,1.15)*.83+.17*im
im=np.sqrt(im*im+np.array([6,10,17])**2)
# Atmospheric perspective and low pockets of ice mist
low=np.exp(-((y-.58)*7)**2)
mist=np.clip(.06*field(12,9)+.022*field(34,28)+.009*field(96,65),-.13,.16)
fog=1-np.exp(-np.maximum(d-3,0)**1.48*.031)
glow=np.exp(-((x+.08)**2*2+(y-.45)**2*3))
color=(.45+.56*glow+low*.12+mist)
im=im*(1-fog[:,:,None])+(color*fog)[:,:,None]*[115,161,190]
im+=((.12+mist)*low*np.clip((d-2)/4,0,1))[:,:,None]*[80,112,135]
im*=np.clip(1-.48*(y-.52)**2-.22*(x+.48)**2,.38,1)[:,:,None]
# Contact shadows on snow beneath the palms and body.
shadow=np.exp(-((abs(x)-.213)/.09)**2-((y-.824)/.024)**2)
shadow+=.78*np.exp(-(x/.24)**2-((y-.752)/.058)**2)
im*=(1-.52*shadow)[:,:,None]
im+=high+blur(high,h*.006)*2+blur(high,h*.018)*3
def save(arr,name):Image.fromarray(np.uint8(np.clip(arr,0,255))).save(name,optimize=True)
save(im,'winter.png')
a=sum(field(i,j,256,1024)*v for i,j,v in [(6,10,.21),(12,18,.1),(26,35,.055),(48,65,.026)])
a=np.clip(.44+a,0,1)*np.sin(np.linspace(0,np.pi,256))[:,None]**2*np.sin(np.linspace(0,np.pi,1024))[None,:]**2
save(np.dstack([np.broadcast_to([166,203,225],(256,1024,3)),a*255]),'mist.png')
