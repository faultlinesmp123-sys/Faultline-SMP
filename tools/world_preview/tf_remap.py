import struct, sys, zipfile
M={'org/bukkit/Material':{'CHAIN':'IRON_CHAIN','GRASS':'SHORT_GRASS'},
'org/bukkit/entity/EntityType':{'BOAT':'OAK_BOAT','CHEST_BOAT':'OAK_CHEST_BOAT','DROPPED_ITEM':'ITEM','ENDER_CRYSTAL':'END_CRYSTAL','ENDER_SIGNAL':'EYE_OF_ENDER','FIREWORK':'FIREWORK_ROCKET','FISHING_HOOK':'FISHING_BOBBER','LEASH_HITCH':'LEASH_KNOT','LIGHTNING':'LIGHTNING_BOLT','MINECART_CHEST':'CHEST_MINECART','MINECART_COMMAND':'COMMAND_BLOCK_MINECART','MINECART_FURNACE':'FURNACE_MINECART','MINECART_HOPPER':'HOPPER_MINECART','MINECART_MOB_SPAWNER':'SPAWNER_MINECART','MINECART_TNT':'TNT_MINECART','MUSHROOM_COW':'MOOSHROOM','PRIMED_TNT':'TNT','SNOWMAN':'SNOW_GOLEM','THROWN_EXP_BOTTLE':'EXPERIENCE_BOTTLE'}}
def rw(b):
    n=struct.unpack('>H',b[8:10])[0]; i=10; cp=[None]*n; pos=[None]*n; k=1
    while k<n:
        t=b[i]; pos[k]=i
        if t==1:
            l=struct.unpack('>H',b[i+1:i+3])[0]; cp[k]=(1,b[i+3:i+3+l]); i+=3+l
        elif t in (3,4): cp[k]=(t,None); i+=5
        elif t in (5,6): cp[k]=(t,None); i+=9; k+=1
        elif t in (7,8,16,19,20): cp[k]=(t,struct.unpack('>H',b[i+1:i+3])[0]); i+=3
        elif t==15: cp[k]=(t,None); i+=4
        elif t in (9,10,11,12,17,18): cp[k]=(t,struct.unpack('>HH',b[i+1:i+5])); i+=5
        k+=1
    end=i; rep={}
    for e in cp:
        if e and e[0]==9:
            c=cp[cp[e[1][0]][1]][1].decode(); nt=cp[e[1][1]][1]; fn=cp[nt[0]][1].decode(); ds=cp[nt[1]][1].decode()
            if c in M and fn in M[c] and ds=='L'+c+';': rep[nt[0]]=M[c][fn]
    if not rep: return b
    out=bytearray(b[:10]); k=1
    while k<n:
        st=pos[k]; t=b[st]
        if k in rep:
            s=rep[k].encode(); out+=bytes([1])+struct.pack('>H',len(s))+s
        else:
            nxt=next((pos[j] for j in range(k+1,n) if pos[j] is not None), end)
            out+=b[st:nxt]
        k+=2 if t in (5,6) else 1
    return bytes(out+b[end:])
zi=zipfile.ZipFile(sys.argv[1]); zo=zipfile.ZipFile(sys.argv[2],'w',zipfile.ZIP_DEFLATED); c=0
for it in zi.infolist():
    d=zi.read(it.filename)
    if it.filename.endswith('.class'):
        d2=rw(d); c+=d2 is not d; d=d2
    zo.writestr(it,d)
print('rewrote',c)
