"""Offline 36 degree orthographic bake. No image files or external libraries required."""
from math import *
import sys
from pathlib import Path
side=512
pixels=bytearray(side*side*4)
def coord(x):return floor((x+80)*(side/160))
def paint(x,z,c,w):
    if 0<=x<side and 0<=z<side:
        i=4*(z*side+x)+c
        pixels[i]=max(pixels[i],min(255,int(w)))
def flare(x,z,rx,rz,weight):
    for iz in range(max(0,coord(z-rz)),min(side,coord(z+rz)+1)):
        dy=(((iz+.5)*160/side-80)-z)/rz
        for ix in range(max(0,coord(x-rx)),min(side,coord(x+rx)+1)):
            dx=(((ix+.5)*160/side-80)-x)/rx
            q=1-dx*dx-dy*dy
            if q>0:paint(ix,iz,0,weight*q*q)
cot=1/tan(radians(36))
for z in range(side):
    for x in range(side):
        r=hypot((x+.5)*160/side-80,(z+.5)*160/side-80)
        pixels[(z*side+x)*4+1]=int(255*(1-.55*exp(-((r-48)*.41)**2)))
for line in Path(sys.argv[1]).read_text().splitlines():
    a,b,c,block=line.split()
    x,y,z=int(a),int(b)-80,int(c)
    if y<0 or block=='barrier':continue
    light=block=='ochre_froglight'
    metal=block in ('waxed_cut_copper','gold_block','waxed_copper_block','waxed_exposed_cut_copper')
    water=1.36 if (abs(x)>48 or (abs(x)>29 and z<-39)) else 0
    zz=z+(y+water)*cot
    for i in range(coord(x-.49),coord(x+.49)+1):
        for j in range(coord(zz-.5),coord(zz+.5+cot)+1):
            paint(i,j,2,10 if not metal else 61)
            if metal or light:paint(i,j,3,164 if light else 68)
    if light and abs(x)<48:flare(x,zz,2.6,6.2,110)
    # Cast a static diagonal grazing-light shadow on the deck
    if y>0:
        i=coord(x+.52*y);j=coord(z+.88*y)
        for dx in range(-2,3):
            for dz in range(-2,3):
                if 0<=i+dx<side and 0<=j+dz<side:
                    k=4*((j+dz)*side+i+dx)+1
                    pixels[k]=min(pixels[k],max(30,35+16*(dx*dx+dz*dz)))
for n in range(40):
    if n in [0,18,19,20,21,22]:continue
    a=n*pi/20
    x,z=49.3*sin(a),49.3*cos(a)
    flare(x,z+1.85,2.4,8.2,218);flare(x,z+1.8,.78,5,255)
for sign in [-1,1]:
    for j in range(20):
        x=sign*(4.55+1.23*j)
        flare(x,-44,1.37,17,118+52*sin(j*4.7))
    for z in range(49,72,4):flare(sign*4.7,z+2.9,1.7,4.2,145)
    for a in [0,pi/4]:
        for i in range(4):
            u=a+i*pi/2
            for j in range(145):
                f=j/144
                x=8.9*(cos(u)*(1-f)-sin(u)*f)
                y=16+8.9*(sin(u)*(1-f)+cos(u)*f)
                for dx in [-1,0,1]:
                    for dz in [-1,0,1]:paint(coord(x)+dx,coord(-59+y*cot)+dz,2,225-61*(abs(dx)+abs(dz)))
Path(sys.argv[2]).write_bytes(pixels)
