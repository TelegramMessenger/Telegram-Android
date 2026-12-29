package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.LinearGradient;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class NexGiftStoreActivity extends BaseFragment {
    private static final String PREFS = "nexgram_local_wallet";
    private SharedPreferences prefs;
    private long userId;
    private LinearLayout root, grid;
    private TextView balanceText;
    private String category = "Все";
    private final Gift[] gifts = new Gift[] {
        new Gift("nex_fox", "NEX Fox", "Милая коллекционная лиса", 250, 0xFF9A63F5, 0xFFFFB45E, 1),
        new Gift("cyber_cat", "Cyber Cat", "Неоновый кот-компаньон", 700, 0xFF2D91E8, 0xFF7BE7FF, 2),
        new Gift("nex_bot", "NEX Bot", "Маленький робот NEX", 1200, 0xFFED9A36, 0xFFFFDF75, 3),
        new Gift("crystal_dragon", "Crystal Dragon", "Кристальный дракон", 2000, 0xFF35BCA8, 0xFFB4FFF0, 4)
    };

    private static class Gift {
        String id, name, description;
        long price;
        int color, accent, art;
        Gift(String id, String name, String description, long price, int color, int accent, int art) {
            this.id=id; this.name=name; this.description=description; this.price=price; this.color=color; this.accent=accent; this.art=art;
        }
    }

    private String key(String suffix) { return "user_" + userId + "_" + suffix; }
    private long balance() { return prefs.getLong(key("balance"), 0); }
    private Set<String> owned() { return new HashSet<>(prefs.getStringSet(key("collectibles"), new HashSet<>())); }

    @Override
    public View createView(Context context) {
        actionBar.setTitle("NEX Gifts");
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        userId = getUserConfig().getClientUserId();
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(30));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        TLRPC.User user = getUserConfig().getCurrentUser();
        String account = user == null ? "Твой аккаунт" : UserObject.getUserName(user);
        TextView eyebrow = text(context, "NEXGRAM  ·  COLLECTIBLES", 11, 0xFFB7C9E9, true);
        TextView title = text(context, "Подарки, которые\nостаются с тобой", 27, Color.WHITE, true);
        LinearLayout hero = new LinearLayout(context);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(18), dp(18), dp(18), dp(17));
        hero.setBackground(gradient(0xFF18294A, 0xFF493A83, 22));
        hero.addView(eyebrow, match());
        LinearLayout.LayoutParams titleLp=match(); titleLp.topMargin=dp(8); hero.addView(title,titleLp);
        TextView subtitle=text(context, account+"  ·  Собирай свою коллекцию",13,0xFFD8E2F8,false);
        LinearLayout.LayoutParams subLp=match(); subLp.topMargin=dp(6); hero.addView(subtitle,subLp);
        LinearLayout.LayoutParams heroLp=match(); heroLp.topMargin=dp(5); heroLp.bottomMargin=dp(14); root.addView(hero,heroLp);

        LinearLayout wallet = new LinearLayout(context);
        wallet.setGravity(Gravity.CENTER_VERTICAL);
        wallet.setPadding(dp(15),dp(13),dp(15),dp(13));
        wallet.setBackground(rounded(Theme.getColor(Theme.key_windowBackgroundWhite),16,0x22000000));
        LinearLayout walletLabels = new LinearLayout(context); walletLabels.setOrientation(LinearLayout.VERTICAL);
        wallet.addView(walletLabels,new LinearLayout.LayoutParams(0,-2,1));
        walletLabels.addView(text(context,"ТВОЙ БАЛАНС",10,0xFF8994A6,true),match());
        balanceText=text(context,format(balance())+" NEX",22,Theme.getColor(Theme.key_windowBackgroundWhiteBlackText),true);
        LinearLayout.LayoutParams balLp=match(); balLp.topMargin=dp(3); walletLabels.addView(balanceText,balLp);
        TextView history=text(context,"↗",24,0xFF8A65E8,true); history.setGravity(Gravity.CENTER); wallet.addView(history,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout.LayoutParams walletLp=match(); walletLp.bottomMargin=dp(16); root.addView(wallet,walletLp);

        TextView heading=text(context,"Магазин подарков",21,Theme.getColor(Theme.key_windowBackgroundWhiteBlackText),true);
        root.addView(heading,match());
        TextView sub=text(context,"Выбери подарок и добавь его в свою коллекцию",13,Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2),false);
        LinearLayout.LayoutParams subp=match(); subp.topMargin=dp(4); root.addView(sub,subp);

        LinearLayout filters=new LinearLayout(context); filters.setOrientation(LinearLayout.HORIZONTAL);
        String[] filtersText={"Все","Редкие","Легендарные"};
        for(String f:filtersText){
            TextView chip=text(context,f,12,category.equals(f)?Color.WHITE:Theme.getColor(Theme.key_windowBackgroundWhiteBlackText),true);
            chip.setGravity(Gravity.CENTER); chip.setPadding(dp(13),dp(9),dp(13),dp(9));
            chip.setBackground(rounded(category.equals(f)?0xFF7658D5:Theme.getColor(Theme.key_windowBackgroundGray),20,0));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-2,-2); cp.rightMargin=dp(7); cp.topMargin=dp(13); filters.addView(chip,cp);
            chip.setOnClickListener(v->{
                category=f;
                for(int k=0;k<filters.getChildCount();k++){
                    TextView other=(TextView)filters.getChildAt(k);
                    boolean active=filtersText[k].equals(f);
                    other.setTextColor(active?Color.WHITE:Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
                    other.setBackground(rounded(active?0xFF7658D5:Theme.getColor(Theme.key_windowBackgroundGray),20,0));
                }
                renderGrid(context);
            });
        }
        root.addView(filters,match());
        grid=new LinearLayout(context); grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gp=match(); gp.topMargin=dp(12); root.addView(grid,gp);
        renderGrid(context);
        TextView note=text(context,"Покупки сейчас работают в локальном тестовом кошельке этого устройства. Реальное списание NEX и отправка подарков между аккаунтами подключаются отдельно.",11,Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2),false);
        LinearLayout.LayoutParams np=match(); np.topMargin=dp(18); root.addView(note,np);
        fragmentView=scroll;
        return fragmentView;
    }

    private void renderGrid(Context c) {
        if(grid==null)return;
        grid.removeAllViews();
        ArrayList<Gift> shown=new ArrayList<>();
        for(Gift g:gifts) if(category.equals("Все") || (category.equals("Редкие") && g.price<=700) || (category.equals("Легендарные") && g.price>700)) shown.add(g);
        for(int i=0;i<shown.size();i+=2){
            LinearLayout row=new LinearLayout(c); row.setOrientation(LinearLayout.HORIZONTAL);
            for(int j=i;j<Math.min(i+2,shown.size());j++){
                Gift g=shown.get(j);
                LinearLayout card=new LinearLayout(c); card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(9),dp(9),dp(9),dp(11));
                card.setBackground(rounded(Theme.getColor(Theme.key_windowBackgroundWhite),18,0x22000000));
                GiftArt art=new GiftArt(c,g);
                card.addView(art,new LinearLayout.LayoutParams(-1,dp(126)));
                TextView name=text(c,g.name,15,Theme.getColor(Theme.key_windowBackgroundWhiteBlackText),true);
                LinearLayout.LayoutParams nl=match(); nl.topMargin=dp(9); card.addView(name,nl);
                TextView desc=text(c,g.description,11,Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2),false);
                LinearLayout.LayoutParams dl=match(); dl.topMargin=dp(3); card.addView(desc,dl);
                boolean has=owned().contains(g.id);
                TextView buy=text(c,has?"В коллекции":format(g.price)+" NEX",12,Color.WHITE,true);
                buy.setGravity(Gravity.CENTER); buy.setPadding(dp(8),dp(10),dp(8),dp(10));
                buy.setBackground(rounded(has?0xFF4C8D78:0xFF7355D6,12,0));
                LinearLayout.LayoutParams bl=match(); bl.topMargin=dp(10); card.addView(buy,bl);
                buy.setOnClickListener(v->{if(!has)purchase(c,g);});
                LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(0,-2,1); rp.rightMargin=dp(j%2==0?6:0); rp.leftMargin=dp(j%2==1?6:0); row.addView(card,rp);
            }
            if(shown.size()%2==1 && i+1>=shown.size()) row.addView(new View(c),new LinearLayout.LayoutParams(0,1,1));
            LinearLayout.LayoutParams rowLp=match(); rowLp.bottomMargin=dp(12); grid.addView(row,rowLp);
        }
    }

    private void purchase(Context c, Gift gift) {
        if(balance()<gift.price){Toast.makeText(c,"Недостаточно NEX. Баланс: "+format(balance()),Toast.LENGTH_SHORT).show();return;}
        new AlertDialog.Builder(c).setTitle("Купить "+gift.name+"?")
            .setMessage("Подарок: "+gift.name+"\nЦена: "+format(gift.price)+" NEX\nПосле покупки он появится в твоей коллекции.")
            .setNegativeButton("Отмена",null).setPositiveButton("Купить", (d,w)->{
                Set<String> items=owned(); items.add(gift.id);
                prefs.edit().putLong(key("balance"),balance()-gift.price).putStringSet(key("collectibles"),items).apply();
                balanceText.setText(format(balance())+" NEX");
                Toast.makeText(c,"Подарок добавлен в коллекцию",Toast.LENGTH_SHORT).show();
                renderGrid(c);
            }).show();
    }

    private static class GiftArt extends View {
        private final Gift gift; private final Paint p=new Paint(3);
        GiftArt(Context c,Gift g){super(c);gift=g;setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        private void fill(Canvas c,Path path,int a,int b){p.setShader(new LinearGradient(0,0,getWidth(),getHeight(),a,b,Shader.TileMode.CLAMP));p.setShadowLayer(dp(7),0,dp(5),0x66000000);c.drawPath(path,p);p.clearShadowLayer();p.setShader(null);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c); float w=getWidth(),h=getHeight();
            p.setShader(new LinearGradient(0,0,w,h,new int[]{gift.color,darken(gift.color),0xFF17223B},null,Shader.TileMode.CLAMP));
            c.drawRoundRect(0,0,w,h,dp(15),dp(15),p);p.setShader(null);
            p.setColor(0x33FFFFFF);c.drawCircle(w*.78f,h*.2f,dp(28),p);
            c.save();c.translate(w/2,h/2+dp(4));float s=Math.min(w,h)*.0032f;c.scale(s,s);
            switch(gift.art){
                case 1: fox(c);break; case 2: cat(c);break; case 3: robot(c);break; default: crystal(c);break;
            }
            c.restore();
            p.setColor(0x55FFFFFF);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));c.drawRoundRect(dp(5),dp(5),w-dp(5),h-dp(5),dp(13),dp(13),p);p.setStyle(Paint.Style.FILL);
        }
        private void fox(Canvas c){
            Path ears=new Path();ears.moveTo(-92,-48);ears.lineTo(-145,-155);ears.lineTo(-40,-113);ears.lineTo(0,-122);ears.lineTo(40,-113);ears.lineTo(145,-155);ears.lineTo(92,-48);ears.close();fill(c,ears,0xFFFFD18B,0xFFDA6A43);
            p.setShader(new LinearGradient(-100,-80,100,130,0xFFFFB35E,0xFFB94C53,Shader.TileMode.CLAMP));c.drawOval(-112,-90,112,130,p);p.setShader(null);
            p.setColor(0xFFFFE9C9);c.drawOval(-72,18,72,112,p);
            p.setColor(0xFF382B45);c.drawOval(-53,-12,-30,18,p);c.drawOval(30,-12,53,18,p);
            p.setColor(0xFF3B2637);c.drawCircle(0,45,13,p);
        }
        private void cat(Canvas c){
            Path ears=new Path();ears.moveTo(-100,-42);ears.lineTo(-118,-142);ears.lineTo(-32,-100);ears.lineTo(32,-100);ears.lineTo(118,-142);ears.lineTo(100,-42);ears.close();fill(c,ears,0xFFB7F8FF,0xFF348BDA);
            p.setShader(new LinearGradient(-90,-80,90,120,0xFF6BE8FF,0xFF3356C5,Shader.TileMode.CLAMP));c.drawRoundRect(-105,-80,105,125,70,70,p);p.setShader(null);
            p.setColor(Color.WHITE);c.drawOval(-66,-10,-28,28,p);c.drawOval(28,-10,66,28,p);
            p.setColor(0xFF15304D);c.drawCircle(-46,8,10,p);c.drawCircle(46,8,10,p);c.drawCircle(0,53,10,p);
        }
        private void robot(Canvas c){
            p.setShader(new LinearGradient(-90,-100,90,120,0xFFFFE58B,0xFFE77837,Shader.TileMode.CLAMP));c.drawRoundRect(-100,-105,100,110,42,42,p);p.setShader(null);
            p.setColor(0xFF49364B);c.drawRoundRect(-66,-48,66,46,24,24,p);
            p.setColor(0xFF8FFFF0);c.drawCircle(-32,-2,13,p);c.drawCircle(32,-2,13,p);
            p.setColor(0xFFFFF1C6);c.drawRoundRect(-35,62,35,78,8,8,p);
            p.setColor(0xFFFFE58B);c.drawRoundRect(-18,-145,18,-100,12,12,p);c.drawCircle(0,-153,14,p);
        }
        private void crystal(Canvas c){
            Path gem=new Path();gem.moveTo(-105,-58);gem.lineTo(-48,-130);gem.lineTo(48,-130);gem.lineTo(105,-58);gem.lineTo(0,140);gem.close();fill(c,gem,0xFFC6FFF3,0xFF2796C8);
            Path left=new Path();left.moveTo(-105,-58);left.lineTo(-48,-130);left.lineTo(0,140);left.close();p.setColor(0x88FFFFFF);c.drawPath(left,p);
            Path right=new Path();right.moveTo(48,-130);right.lineTo(105,-58);right.lineTo(0,140);right.close();p.setColor(0x663BFFF0);c.drawPath(right,p);
        }
    }

    private TextView text(Context c,String value,int size,int color,boolean bold){TextView v=new TextView(c);v.setText(value);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private LinearLayout.LayoutParams match(){return new LinearLayout.LayoutParams(-1,-2);}
    private GradientDrawable rounded(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private GradientDrawable gradient(int a,int b,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
    private String format(long n){return String.format(java.util.Locale.US,"%,d",n).replace(',',' ');}
    private static int darken(int color){return Color.rgb((int)(Color.red(color)*.72f),(int)(Color.green(color)*.72f),(int)(Color.blue(color)*.72f));}
}
