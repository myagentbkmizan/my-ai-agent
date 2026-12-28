package com.muntasir.calculated;

import android.app.*;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.*;
import java.text.DecimalFormat;
import java.util.*;

public class MainActivity extends Activity {
    private LinearLayout root, keys;
    private TextView display, expression;
    private String input="", expressionText="";
    private boolean scientific=false, light=false;
    private int angleMode=0; // 0 DEG, 1 RAD, 2 GRAD
    private final ArrayList<String> history=new ArrayList<>();
    private final DecimalFormat fmt=new DecimalFormat("0.##########");
    private int bg,panel,fg,muted,accent,keyBg;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        light=getPreferences(0).getBoolean("light",false);
        angleMode=getPreferences(0).getInt("angleMode",0);
        input=getPreferences(0).getString("input","");
        String saved=getPreferences(0).getString("history","");
        if(!saved.isEmpty()) history.addAll(Arrays.asList(saved.split("\\n")));
        render();
    }
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private void colors(){
        bg=light?0xFFF4F5F8:0xFF101114; panel=light?0xFFFFFFFF:0xFF1B1D23;
        fg=light?0xFF17191F:0xFFF5F6FA; muted=light?0xFF777D89:0xFF9DA3B0;
        accent=0xFFFFA51E; keyBg=light?0xFFE8EAF0:0xFF292C34;
    }
    private GradientDrawable shape(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    private TextView label(String s,int z,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);t.setGravity(Gravity.CENTER);return t;}
    private void render(){
        colors(); root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(8),dp(12),dp(8));root.setBackgroundColor(bg);setContentView(root);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);root.addView(header,new LinearLayout.LayoutParams(-1,dp(52)));
        TextView title=label("🧮  Muntasir Calculated",19,fg);title.setGravity(Gravity.CENTER_VERTICAL);title.setTypeface(null,Typeface.BOLD);header.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        TextView theme=label(light?"☾":"☀",23,accent);header.addView(theme,new LinearLayout.LayoutParams(dp(44),-1));
        theme.setOnClickListener(v->{light=!light;getPreferences(0).edit().putBoolean("light",light).apply();render();});
        LinearLayout screen=new LinearLayout(this);screen.setOrientation(1);screen.setGravity(Gravity.BOTTOM|Gravity.RIGHT);screen.setPadding(dp(14),dp(10),dp(14),dp(10));screen.setBackground(shape(panel,20));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,0,1);sp.setMargins(0,dp(6),0,dp(8));root.addView(screen,sp);
        expression=label(expressionText,15,muted);expression.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);screen.addView(expression,new LinearLayout.LayoutParams(-1,dp(30)));
        display=label(input.isEmpty()?"0":input,36,fg);display.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);display.setSingleLine(true);screen.addView(display,new LinearLayout.LayoutParams(-1,dp(66)));
        LinearLayout modes=new LinearLayout(this);modes.setGravity(Gravity.CENTER_VERTICAL);root.addView(modes,new LinearLayout.LayoutParams(-1,dp(42)));
        TextView mode=label(scientific?"SCIENTIFIC":"BASIC",13,accent);mode.setTypeface(null,Typeface.BOLD);modes.addView(mode,new LinearLayout.LayoutParams(0,-1,1));
        mode.setOnClickListener(v->{scientific=!scientific;render();});
        TextView hist=label("HISTORY",12,muted);modes.addView(hist,new LinearLayout.LayoutParams(dp(78),-1));hist.setOnClickListener(v->showHistory());
        TextView angle=label(new String[]{"DEG","RAD","GRAD"}[angleMode],13,muted);modes.addView(angle,new LinearLayout.LayoutParams(dp(62),-1));
        angle.setOnClickListener(v->{angleMode=(angleMode+1)%3;getPreferences(0).edit().putInt("angleMode",angleMode).apply();render();});
        keys=new LinearLayout(this);keys.setOrientation(1);root.addView(keys,new LinearLayout.LayoutParams(-1,-2));
        if(scientific){
            addRow("sin","cos","tan","asin","acos");
            addRow("atan","cot","sec","csc","log");
            addRow("ln","√","∛","x²","x³");
            addRow("xʸ","1/x","!","π","e");
            addRow("(",")","7","8","9");
            addRow("AC","⌫","4","5","6");
            addRow("÷","×","1","2","3");
            addRow("−","+","±","0",".");
            addRow("%","=","DEG/RAD","GRAD","");
        }else{
            addRow("AC","⌫","%","÷");
            addRow("7","8","9","×");addRow("4","5","6","−");addRow("1","2","3","+");addRow("±","0",".","=");
        }
    }
    private void addRow(String... vals){
        LinearLayout row=new LinearLayout(this);row.setOrientation(0);keys.addView(row,new LinearLayout.LayoutParams(-1,dp(56)));
        for(String s:vals){TextView k=label(s,s.length()>3?12:18,fg);int c=s.equals("=")?accent:(isOperator(s)?(light?0xFFD7E5FF:0xFF173D70):keyBg);
            if(isOperator(s)&&!s.equals("="))k.setTextColor(light?0xFF1556A0:0xFF8EC5FF);
            k.setBackground(shape(c,13));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(50),1);p.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(k,p);
            if(!s.isEmpty())k.setOnClickListener(v->press(s));
        }
    }
    private boolean isOperator(String s){return Arrays.asList("AC","⌫","%","÷","×","−","+","=","sin","cos","tan","asin","acos","atan","cot","sec","csc","log","ln","√","∛","x²","x³","xʸ","1/x","!").contains(s);}
    private void press(String s){
        try{
            if(s.equals("AC")){input="";expressionText="";}
            else if(s.equals("⌫")){if(!input.isEmpty())input=input.substring(0,input.length()-1);}
            else if(s.equals("=")){double v=new Parser(input,angleMode).parse();if(!Double.isFinite(v))throw new IllegalArgumentException();String a=fmt.format(v);expressionText=input+" =";history.add(0,expressionText+" "+a);if(history.size()>100)history.remove(history.size()-1);saveHistory();input=a;}
            else if(s.equals("±")){if(!input.isEmpty())input=input.startsWith("-")?input.substring(1):"-"+input;}
            else if(s.equals("π"))input+="pi";else if(s.equals("e"))input+="e";
            else if(s.equals("DEG/RAD"))angleMode=angleMode==0?1:0;
            else if(s.equals("GRAD"))angleMode=2;
            else if(Arrays.asList("sin","cos","tan","asin","acos","atan","cot","sec","csc","log","ln","√","∛","x²","x³","1/x").contains(s)){
                if(input.isEmpty())return;String fn=s.equals("√")?"sqrt":s.equals("∛")?"cbrt":s.equals("x²")?"square":s.equals("x³")?"cube":s.equals("1/x")?"recip":s;
                input=fn+"("+input+")";
            }else if(s.equals("!"))input+="!";
            else if(s.equals("xʸ"))input+="^";
            else input+=s.equals("÷")?"/":s.equals("×")?"*":s.equals("−")?"-":s;
        }catch(Exception e){expressionText="Invalid expression";input="";}
        getPreferences(0).edit().putString("input",input).putInt("angleMode",angleMode).apply();render();
    }
    private void saveHistory(){StringBuilder b=new StringBuilder();for(String h:history){if(b.length()>0)b.append("\\n");b.append(h);}getPreferences(0).edit().putString("history",b.toString()).apply();}
    private void showHistory(){StringBuilder b=new StringBuilder();for(String h:history)b.append(h).append("\\n");new AlertDialog.Builder(this).setTitle("Calculation History").setMessage(b.length()==0?"No history yet":b.toString()).setPositiveButton("Close",null).setNeutralButton("Clear",(d,w)->{history.clear();saveHistory();}).show();}

    private static class Parser{
        final String s;int p=0;final int mode;
        Parser(String in,int m){s=in.replace(" ","");mode=m;}
        double parse(){if(s.isEmpty())throw new IllegalArgumentException();double v=expr();if(p!=s.length())throw new IllegalArgumentException();return v;}
        boolean eat(char c){if(p<s.length()&&s.charAt(p)==c){p++;return true;}return false;}
        double expr(){double v=term();while(true){if(eat('+'))v+=term();else if(eat('-'))v-=term();else return v;}}
        double term(){double v=power();while(true){if(eat('*'))v*=power();else if(eat('/'))v/=power();else return v;}}
        double power(){double v=unary();if(eat('^'))v=Math.pow(v,power());return v;}
        double unary(){if(eat('+'))return unary();if(eat('-'))return -unary();double v=atom();while(true){if(eat('%'))v/=100.0;else if(eat('!'))v=fact(v);else return v;}}
        double fact(double x){if(x<0||x>170||x!=Math.floor(x))throw new IllegalArgumentException();double r=1;for(int i=2;i<=(int)x;i++)r*=i;return r;}
        double toRad(double x){return mode==0?Math.toRadians(x):mode==2?x*Math.PI/200.0:x;}
        double fromRad(double x){return mode==0?Math.toDegrees(x):mode==2?x*200.0/Math.PI:x;}
        double atom(){
            if(eat('(')){double v=expr();if(!eat(')'))throw new IllegalArgumentException();return v;}
            if(p<s.length()&&Character.isLetter(s.charAt(p))){int st=p;while(p<s.length()&&Character.isLetter(s.charAt(p)))p++;String n=s.substring(st,p);
                if(n.equals("pi"))return Math.PI;if(n.equals("e"))return Math.E;if(!eat('('))throw new IllegalArgumentException();double x=expr();if(!eat(')'))throw new IllegalArgumentException();
                double a=toRad(x);switch(n){
                    case "sin":return Math.sin(a);case "cos":return Math.cos(a);case "tan":return Math.tan(a);
                    case "cot":return 1.0/Math.tan(a);case "sec":return 1.0/Math.cos(a);case "csc":return 1.0/Math.sin(a);
                    case "asin":return fromRad(Math.asin(x));case "acos":return fromRad(Math.acos(x));case "atan":return fromRad(Math.atan(x));
                    case "log":return Math.log10(x);case "ln":return Math.log(x);case "sqrt":return Math.sqrt(x);case "cbrt":return Math.cbrt(x);
                    case "square":return x*x;case "cube":return x*x*x;case "recip":return 1.0/x;default:throw new IllegalArgumentException();
                }}
            int st=p;while(p<s.length()&&(Character.isDigit(s.charAt(p))||s.charAt(p)=='.'))p++;if(st==p)throw new IllegalArgumentException();return Double.parseDouble(s.substring(st,p));
        }
    }
}