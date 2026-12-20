#!/usr/bin/env python3
"""Design mockups (NOT device screenshots) for Private DNS Toggle v5.0.
Exact palettes -- keep in sync with README.md theme table.
Exact colours from app ThemePalette.java / res/values/colors.xml:
Slate & Amber (dark):  bg #1B1F23 surface #252A30 border #343A41 text #E8E6E1
                       muted #9AA0A6 accent #D9972B on-accent #1B1F23
                       off #5B6470 off-text #F2F0EB
Paper & Ink (light):   bg #F5F1EA surface #FFFFFF border #DDD6C8 text #1F2328
                       muted #6B6F73 accent #1F5F5B on-accent #FFFFFF
                       off #8A8F94 off-text #FFFFFF
"""
from PIL import Image, ImageDraw, ImageFont
import os
W,H=900,1600
B="/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
R="/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
def f(p,s): return ImageFont.truetype(p,s)
THEMES={
 "dark": dict(bg="#1B1F23",surface="#252A30",border="#343A41",text="#E8E6E1",
   muted="#9AA0A6",accent="#D9972B",on_accent="#1B1F23",off="#5B6470",off_text="#F2F0EB",
   label="Slate & Amber  -  dark"),
 "light": dict(bg="#F5F1EA",surface="#FFFFFF",border="#DDD6C8",text="#1F2328",
   muted="#6B6F73",accent="#1F5F5B",on_accent="#FFFFFF",off="#8A8F94",off_text="#FFFFFF",
   label="Paper & Ink  -  light"),
}
def center(d,y,s,font,fill):
    w=d.textlength(s,font=font); d.text(((W-w)/2,y),s,font=font,fill=fill); return y+font.size
def rr(d,box,r,**kw): d.rounded_rectangle(box,radius=r,**kw)
def mock(name,t):
    im=Image.new("RGB",(W,H),t["bg"]); d=ImageDraw.Draw(im)
    d.text((48,36),"9:41",font=f(B,34),fill=t["text"])
    d.text((W-190,36),"5G  ▰▰▰",font=f(R,30),fill=t["muted"])
    # badge: amber circle + power mark
    cx,cy,r=W//2,215,72
    d.ellipse([cx-r,cy-r,cx+r,cy+r],fill=t["accent"])
    d.arc([cx-34,cy-26,cx+34,cy+42],start=-55,end=235,fill=t["on_accent"],width=11)
    d.line([cx,cy-48,cx,cy-2],fill=t["on_accent"],width=11)
    y=center(d,325,"Private DNS Toggle",f(B,56),t["text"])
    y=center(d,y+18,"One tap to switch your Private DNS",f(R,32),t["muted"])
    # card
    x0,x1,cy0,cy1=64,W-64,520,1085
    rr(d,[x0,cy0,x1,cy1],44,fill=t["surface"],outline=t["border"],width=3)
    y=center(d,cy0+36,"CHOOSE DNS",f(B,28),t["accent"])
    # dropdown
    rr(d,[x0+40,cy0+105,x1-40,cy0+205],26,fill=t["bg"],outline=t["border"],width=3)
    d.text((x0+72,cy0+133),"Ad Blocking",font=f(B,36),fill=t["text"])
    d.text((x1-115,cy0+130),"▾",font=f(B,40),fill=t["accent"])
    # ON / OFF
    rr(d,[x0+40,cy0+240,x1-40,cy0+365],30,fill=t["accent"])
    center(d,cy0+272,"Turn ON DNS",f(B,40),t["on_accent"])
    rr(d,[x0+40,cy0+390,x1-40,cy0+515],30,fill=t["off"])
    center(d,cy0+422,"Turn OFF DNS",f(B,40),t["off_text"])
    center(d,cy1+34,"●  Ready — direct method / accessibility",f(B,30),t["accent"])
    # widget preview
    wx0,wx1,wy=180,W-180,1215
    rr(d,[wx0,wy,wx1,wy+120],36,fill=t["surface"],outline=t["border"],width=3)
    d.text((wx0+36,wy+40),"DNS",font=f(B,32),fill=t["muted"])
    rr(d,[wx0+150,wy+24,wx0+320,wy+96],24,fill=t["accent"])
    d.text((wx0+205,wy+40),"ON",font=f(B,34),fill=t["on_accent"])
    rr(d,[wx0+340,wy+24,wx1-28,wy+96],24,fill=t["off"])
    d.text((wx0+392,wy+40),"OFF",font=f(B,34),fill=t["off_text"])
    center(d,1395,"Version 5.0",f(R,30),t["muted"])
    center(d,1450,t["label"],f(B,30),t["text"])
    center(d,1510,"Design mockup — not a device screenshot",f(R,26),t["muted"])
    out=os.path.join(os.path.dirname(__file__),"screenshots",name+".png")
    im.save(out); print(out,im.size)
for n,t in THEMES.items(): mock(n,t)
