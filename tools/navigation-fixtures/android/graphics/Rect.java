package android.graphics;
public class Rect {public int left,top,right,bottom;public Rect(){this(0,0,10,10);}public Rect(int a,int b,int c,int d){left=a;top=b;right=c;bottom=d;}public boolean equals(Object other){if(!(other instanceof Rect))return false;Rect r=(Rect)other;return left==r.left&&top==r.top&&right==r.right&&bottom==r.bottom;}public int hashCode(){return left*31+top;}}
