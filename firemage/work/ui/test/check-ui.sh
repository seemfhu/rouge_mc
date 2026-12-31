#!/bin/bash
# Run at project root. For a packet monitor that catches stale/empty clicks
# we substitute only the FireView transport; all GUI code is linked as-is.
set -euo pipefail
tmp=$(mktemp -d work/ui/test/check-XXXXXX)
trap 'rm -rf "$tmp"' EXIT
exports=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
javac=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8)
"${javac[@]}" "${exports[@]}" -d "$tmp/patch" work/core/patch/Apply.java work/ui/patch/UiPatch.java
java "${exports[@]}" -cp "$tmp/patch" Apply reference/base.jar "$tmp/classes" UiPatch
cat > "$tmp/FireView.java" <<'JAVA'
package io.embercrypt;
public final class FireView{
 public int mode,progress,insights,ritual,streak,waiting,origin,offer,form,charge,token,coins,price,level,xp,pending=-1;
 public boolean etched,prayed,autoDraft=true,deferred,queued,awake,shopping,near,canOpen,nativeMana,recovering,premium;
 public float mana,max,power,regen,cdr,speed,crit,critDmg;
 public int[] levels=new int[FireCard.COUNT],hand={},timers=new int[8];
 public int lv(int id){return levels[id];}
 public static FireView view;
 public static FireView current(){return view;}
 public int sent=-1;
 public void act(int n){if(sent!=-1)throw new AssertionError("duplicate command");sent=n;}
 public int[] resonances(){return java.util.Arrays.stream(FireCard.ECHOES).filter(i->lv(i)>0).limit(3).toArray();}
}
JAVA
cp="$tmp/classes:reference/base.jar:source/build/api"
"${javac[@]}" -source 17 -target 17 -cp "$cp" -d "$tmp/classes" "$tmp/FireView.java" work/combat/src/io/embercrypt/{FireText,FireRates}.java work/core/src/io/embercrypt/FireCard.java work/ui/src/io/embercrypt/client/*.java work/ui/test/HudCheck.java
java -Xverify:all -cp "$cp" io.embercrypt.client.HudCheck
