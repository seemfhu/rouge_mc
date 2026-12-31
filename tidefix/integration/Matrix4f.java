package org.joml; public class Matrix4f implements Matrix4fc { public float[] get(float[] a){a[0]=v;return a;}
 public float v;
 public Matrix4f(){v=1;}
 public Matrix4f(Matrix4fc a){set(a);}
 public Matrix4f set(Matrix4fc a){v=((Matrix4f)a).v;return this;}
 public Matrix4f mul(Matrix4fc a){v*=((Matrix4f)a).v;return this;}
}
