import numpy as np
from PIL import Image
L=lambda n:np.asarray(Image.open(n+'.png').convert('RGB')).astype(float)
def d(a,b,crop=True):
    x,y=L(a),L(b)
    if crop:
        h,w,_=x.shape; x=x[int(h*.2):int(h*.6),int(w*.2):int(w*.6)]; y=y[int(h*.2):int(h*.6),int(w*.2):int(w*.6)]
    return abs(x-y).mean()
print('size',L('off').shape)
print('off vs zero (should be same):',round(d('off','zero',False),3))
for k in ('yaw','pitch','both','late'):
    print(k,'unwarped vs true',round(d('off',k+'_true'),2),'| warped vs true',round(d(k+'_warp',k+'_true'),2))
print('late_warp vs yaw_warp',round(d('late_warp','yaw_warp',False),3))
# best residual shift between warp and truth
for k in ('yaw','pitch','both','late'):
    a=L(k+'_warp').mean(2); b=L(k+'_true').mean(2); h,w=a.shape; best=None
    A=a[120:300,250:600]
    for dy in range(-12,13):
        for dx in range(-12,13):
            e=abs(A-b[120+dy:300+dy,250+dx:600+dx]).mean()
            if best is None or e<best[0]: best=(round(e,2),dx,dy)
    print(k,'best residual shift (err,dx,dy)',best)
ims=[Image.open(n+'.png').convert('RGB') for n in ('off','yaw_true','yaw_warp','late_warp','both_true','both_warp')]
w,h=ims[0].size; s=Image.new('RGB',(w*2,h*3))
for i,m in enumerate(ims): s.paste(m,((i%2)*w,(i//2)*h))
s.save('sheet.png')
