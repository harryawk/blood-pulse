"""Retarget Blood's Android arm64 LLVM IR to x86_64 so the benchmark runs natively on an emulator. Test use only.

usage: python bench/retarget_x86_64.py IR_DIR OUT_DIR   (IR_DIR from: blood build pulse.main --emit ir --target android-arm64 -o IR_DIR)
Then compile with the flags in IR_DIR/MANIFEST.txt, link with the NDK, and stub blood_last_trap_code/msg.
"""
import sys,glob,os,re
src,dst=sys.argv[1:3]; os.makedirs(dst,exist_ok=True)
DEF='''
define internal <16 x i8> @x_addp(<16 x i8> %a, <16 x i8> %b) alwaysinline {
  %e = shufflevector <16 x i8> %a, <16 x i8> %b, <16 x i32> <i32 0,i32 2,i32 4,i32 6,i32 8,i32 10,i32 12,i32 14,i32 16,i32 18,i32 20,i32 22,i32 24,i32 26,i32 28,i32 30>
  %o = shufflevector <16 x i8> %a, <16 x i8> %b, <16 x i32> <i32 1,i32 3,i32 5,i32 7,i32 9,i32 11,i32 13,i32 15,i32 17,i32 19,i32 21,i32 23,i32 25,i32 27,i32 29,i32 31>
  %r = add <16 x i8> %e, %o
  ret <16 x i8> %r
}
declare <16 x i8> @llvm.x86.ssse3.pshuf.b.128(<16 x i8>, <16 x i8>)
define internal <16 x i8> @x_tbl1(<16 x i8> %t, <16 x i8> %i) alwaysinline {
  %s = call <16 x i8> @llvm.x86.ssse3.pshuf.b.128(<16 x i8> %t, <16 x i8> %i)
  %c = icmp ult <16 x i8> %i, splat (i8 16)
  %r = select <16 x i1> %c, <16 x i8> %s, <16 x i8> zeroinitializer
  ret <16 x i8> %r
}
declare void @llvm.x86.sse2.pause()
define internal void @x_isb(i32 %x) alwaysinline {
  call void @llvm.x86.sse2.pause()
  ret void
}
'''
for f in glob.glob(src+'/*.ll'):
    s=open(f,encoding='utf-8').read()
    s=re.sub(r'target datalayout = .*','target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"',s)
    s=re.sub(r'target triple = .*','target triple = "x86_64-unknown-linux-android28"',s)
    s=re.sub(r'(?m)^declare .*@llvm\.aarch64\..*\n','',s)
    n=s
    for a,b in(('@llvm.aarch64.neon.addp.v16i8','@x_addp'),('@llvm.aarch64.neon.tbl1.v16i8','@x_tbl1'),('@llvm.aarch64.isb','@x_isb')): n=n.replace(a,b)
    if n!=s:n+=DEF
    n=n.replace('"target-cpu"="generic"','"target-cpu"="x86-64" "target-features"="+sse4.2,+popcnt,+ssse3"')
    n=n.replace('@syscall(i64 98,','@syscall(i64 202,')
    assert 'aarch64' not in n,f
    open(os.path.join(dst,os.path.basename(f)),'w',encoding='utf-8',newline='\n').write(n)
