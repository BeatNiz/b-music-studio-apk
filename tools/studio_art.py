"""Artwork and compact raster icons for pre-vector Android. Run from the project root."""
from pathlib import Path
from PIL import Image, ImageDraw
from studio_mark import generate as generate_mark

RES = Path("res")
INK = "#262527"
GREEN = "#79500e"
CREAM = "#f6f3e9"
PEACH = "#f6c366"
PAPER = "#fffcf6"

def canvas(size):
    image = Image.new("RGBA", (size, size))
    return image, ImageDraw.Draw(image)

def save(image, folder, name, size):
    dest = RES / folder
    dest.mkdir(exist_ok=True)
    image.resize((size,size), Image.Resampling.LANCZOS).save(dest/(name+".png"),optimize=True)

def sleeve(which):
    if which == 0:return Image.open("artwork/logo-bms.png").convert("RGBA")
    img,d=canvas(512)
    bg,fg,accent=[("#dfc485","#65512d","#fff1cb"),("#cbcad0","#52545d","#f4dbad"),
                  ("#d4b095","#734b36","#ffdfac"),("#bfc6cd","#4b5965","#f1c66e")][which-1]
    d.rectangle((0,0,512,512),fill=bg)
    if which in (1,3):
        for i in range(11):
            r=350-i*20; d.arc((365-r,410-r,365+r,410+r),180,360,fill=fg,width=10)
        d.ellipse((64,57,162,155),fill=accent)
    else:
        for i in range(9):
            x=-90+i*53;d.polygon([(x,446),(x+170,85),(x+192,85),(x+22,446)],fill=fg)
        d.ellipse((305,235,507,437),fill=accent)
    return img

for n in range(5):
    art=sleeve(n)
    save(art,"drawable-nodpi","sleeve_"+str(n),224 if n==0 else 144)
    save(art,"drawable-nodpi","thumb_"+str(n),48)

generate_mark()

def icon(name, color):
    k=8; im,d=canvas(24*k)
    def line(*points):
        pts=[(int(x*k),int(y*k)) for x,y in points]
        d.line(pts,fill=color,width=2*k,joint="curve")
        for x,y in (pts[0],pts[-1]):d.ellipse((x-k,y-k,x+k,y+k),fill=color)
    def circle(x,y,r,fill=False):
        d.ellipse(tuple(int(i*k) for i in (x-r,y-r,x+r,y+r)),outline=color,fill=color if fill else None,width=2*k)
    if name=="play":d.polygon([(7*k,4*k),(20*k,12*k),(7*k,20*k)],fill=color)
    elif name=="pause":
        for x in [6,14]:d.rounded_rectangle((x*k,4*k,(x+4)*k,20*k),radius=k,fill=color)
    elif name=="next":d.polygon([(4*k,4*k),(16*k,12*k),(4*k,20*k)],fill=color);line((19,5),(19,19))
    elif name=="stop":d.rounded_rectangle((5*k,5*k,19*k,19*k),radius=k,fill=color)
    elif name=="bluetooth":line((7,7),(17,17),(12,21),(12,3),(17,7),(7,17))
    elif name=="settings":
        import math
        for j in range(8):
            angle=j*math.pi/4
            line((12+7*math.cos(angle),12+7*math.sin(angle)),(12+9*math.cos(angle),12+9*math.sin(angle)))
        circle(12,12,7);circle(12,12,2.4)
    elif name=="mix":
        for x,y in [(5,8),(12,16),(19,10)]:line((x,4),(x,20));line((x-2,y),(x+2,y))
    elif name=="mic":
        d.rounded_rectangle((9*k,3*k,15*k,14*k),radius=3*k,outline=color,width=2*k)
        d.arc((5*k,4*k,19*k,18*k),0,180,fill=color,width=2*k);line((12,18),(12,21));line((8,21),(16,21))
    elif name=="queue":
        for y in (5,11,17):line((3,y),(14 if y==5 else 11,y))
        line((16,11),(16,18));circle(14,18,2,True);line((16,11),(20,10))
    elif name=="search":circle(10,10,6);line((15,15),(20,20))
    elif name=="bookmark":line((6,4),(18,4),(18,21),(12,17),(6,21),(6,4))
    elif name=="saved":d.polygon([(6*k,4*k),(18*k,4*k),(18*k,21*k),(12*k,17*k),(6*k,21*k)],fill=color)
    elif name=="wave":
        for x,t in [(3,10),(7,6),(12,3),(17,7),(21,10)]:line((x,t),(x,24-t))
    elif name=="loop":
        line((4,12),(4,7),(18,7));line((16,4),(19,7),(16,10))
        line((20,12),(20,17),(6,17));line((8,14),(5,17),(8,20))
    elif name=="chevron":line((9,6),(15,12),(9,18))
    elif name=="tempo":
        line((5,19),(10,4),(14,4),(19,19),(5,19));line((12,16),(19,7))
    elif name=="pitch":line((7,4),(7,11),(12,15),(17,11),(17,4));line((12,15),(12,21))
    elif name=="eq":
        for x,t in [(4,12),(9,5),(14,8),(19,3)]:line((x,t),(x,20))
    return im

for name in ("play","pause","stop","next","mix","mic","queue","search","bookmark","saved","wave","loop","chevron","tempo","pitch","eq","settings","bluetooth"):
    color=PAPER if name in ("eq","bookmark","next") else PEACH if name=="saved" else INK
    for bucket,mult in (("drawable-mdpi",1),("drawable-xhdpi",2)):
        save(icon(name,color),bucket,"ic_"+name,20*mult)


# The quiet arcs link the player surface to the printed sleeve.
grooves,d=canvas(640)
for radius in range(75,410,19):
    d.arc((350-radius,26-radius,350+radius,26+radius),10,175,fill=(229,196,136,36),width=2)
tile=grooves.crop((0,0,640,275)).resize((288,124),Image.Resampling.LANCZOS)
tile.save(RES/"drawable-nodpi"/"player_grooves.png",optimize=True)

# Checkable controls keep their native semantics on Android 4.
for control in ("check","radio"):
    for state in ("on","off"):
        img,d=canvas(128)
        box=(12,24,88,100)
        colors=dict(fill="#f2e1bd" if state=="on" else PAPER,outline="#735019" if state=="on" else "#81776b",width=6)
        if control=="radio":d.ellipse(box,**colors)
        else:d.rounded_rectangle(box,14,**colors)
        if state=="on":
            if control=="radio":d.ellipse((33,45,67,79),fill="#735019")
            else:d.line([(25,62),(43,80),(76,44)],fill="#624410",width=9)
        for size,bucket in [(32,"drawable-mdpi"),(64,"drawable-xhdpi")]:
            save(img,bucket,control+"_"+state,size)
