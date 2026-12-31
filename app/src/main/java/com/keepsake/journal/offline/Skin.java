package com.keepsake.journal.offline;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** The native lock and quick-entry panels use the same colors and type as Studio. */
final class Skin {
    private static final String[][] palette={
        {"#fff4ef", "#fffcf7", "#522933", "#b53854", "#ffdce0", "#efbaae", "#865563", "fraunces", "nunito"},
        {"#fff0f7", "#fffaff", "#612c58", "#a5387e", "#fbd4ed", "#edafcd", "#895480", "caveat-bold", "nunito"},
        {"#f3efdc", "#fffcee", "#323e27", "#4f693b", "#dce7b9", "#bbc396", "#65714b", "fraunces", "dm-sans"},
        {"#000000", "#000000", "#ffffff", "#eeeeee", "#222222", "#444444", "#bdbdbd", "dm-sans", "dm-sans"},
        {"#11152e", "#1d2344", "#f6f1ff", "#e5cd89", "#353662", "#555480", "#c1c5e3", "playfair-display", "dm-sans"},
        {"#e9d4ad", "#fff0d2", "#50361f", "#894021", "#f4d6ad", "#b59168", "#755433", "playfair-display", "lora"},
        {"#e3f6ff", "#fbfeff", "#183f61", "#265f98", "#cce9fe", "#a4cdea", "#436b87", "nunito", "nunito"},
        {"#f3ecff", "#fcf9ff", "#452e62", "#7545ad", "#e5d5ff", "#c6a7ed", "#765c8d", "lora", "nunito"},
        {"#f9e3d0", "#fff4e7", "#5b2e24", "#9c3f29", "#f5c4a5", "#d59a7c", "#875344", "fraunces", "space-grotesk"},
        {"#dce7e8", "#f2f7f7", "#213942", "#315e6e", "#c1d8dc", "#97b3bc", "#526e79", "lora", "dm-sans"},
        {"#fff1bd", "#fffbe3", "#202f31", "#11615b", "#aee4ca", "#28413e", "#4c6159", "dm-mono", "dm-mono"},
        {"#ffffff", "#ffffff", "#151515", "#181818", "#f2f2f2", "#dedede", "#616161", "dm-sans", "dm-sans"},
        {"#fff5f7", "#fffdfc", "#59354c", "#a43b63", "#ffdfeb", "#f2bdce", "#80586b", "fraunces", "nunito"},
        {"#070914", "#10152a", "#f1f5ff", "#49f6ed", "#182e45", "#375676", "#a6bdd8", "space-grotesk", "dm-sans"},
    };
    final Context c;
    final int bg,paper,ink,accent,tint,line,dim,contrast,radius;
    final boolean dark;
    final Typeface title,body;
    static SharedPreferences settings(Context c){return c.getSharedPreferences("security",0);}
    Skin(Context context){
        c=context;
        int i=settings(c).getInt("skin",0);
        if(i<0||i>=palette.length)i=0;
        String[] p=palette[i];
        bg=Color.parseColor(p[0]);paper=Color.parseColor(p[1]);ink=Color.parseColor(p[2]);
        accent=Color.parseColor(p[3]);tint=Color.parseColor(p[4]);line=Color.parseColor(p[5]);
        dim=Color.parseColor(p[6]);dark=i==3||i==4||i==13;
        contrast=dark?0xff161427:Color.WHITE;
        radius=new int[]{22,23,18,2,18,2,31,18,10,8,0,2,26,9}[i];
        title=Typeface.createFromAsset(c.getAssets(),"fonts/"+p[7]+".ttf");
        body=Typeface.createFromAsset(c.getAssets(),"fonts/"+p[8]+".ttf");
    }
    int dp(int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    GradientDrawable fill(int color,int r){
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);shape.setCornerRadius(dp(r));return shape;
    }
    TextView label(String s,int size,int color,Typeface font){
        TextView v=new TextView(c);v.setText(s);v.setTypeface(font);v.setTextSize(size);
        v.setTextColor(color);v.setGravity(Gravity.CENTER);return v;
    }
    Button action(String s,boolean primary,View.OnClickListener listener){
        Button b=new Button(c);
        b.setAllCaps(false);b.setTypeface(body,Typeface.BOLD);b.setTextSize(16);
        b.setTextColor(primary?contrast:accent);b.setText(s);b.setMinHeight(dp(50));
        b.setBackgroundTintList(null);
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33000000),
                fill(primary?accent:tint,Math.min(radius,24)),null));
        b.setOnClickListener(listener);return b;
    }
    View cover(View.OnClickListener unlock){
        ScrollView scroll=new ScrollView(c);
        scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{bg,bg,tint}));
        LinearLayout outer=new LinearLayout(c);outer.setGravity(Gravity.CENTER);
        outer.setPadding(dp(24),dp(20),dp(24),dp(20));
        scroll.addView(outer,new FrameLayout.LayoutParams(-1,-2));
        LinearLayout card=new LinearLayout(c);card.setGravity(Gravity.CENTER);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(24),dp(36),dp(24),dp(28));
        GradientDrawable shape=fill(paper,radius);shape.setStroke(dp(1),line);card.setBackground(shape);
        card.setElevation(dp(3));outer.addView(card,new LinearLayout.LayoutParams(Math.min(dp(380),
                c.getResources().getDisplayMetrics().widthPixels-dp(48)),-2));
        ImageView lock=new ImageView(c);lock.setImageResource(R.drawable.lock_badge);
        lock.setColorFilter(accent);lock.setBackground(fill(tint,42));int inset=dp(18);
        lock.setPadding(inset,inset,inset,inset);card.addView(lock,dp(80),dp(80));
        TextView brand=label("KeepSake",34,ink,title);
        brand.setPadding(0,dp(18),0,dp(6));card.addView(brand);
        TextView hint=label("Your journal is locked.",16,dim,body);
        hint.setPadding(0,0,0,dp(26));card.addView(hint);
        card.addView(action("Unlock KeepSake",true,unlock),-1,-2);
        return scroll;
    }
}
