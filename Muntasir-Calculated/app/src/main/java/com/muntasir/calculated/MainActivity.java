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
    private String input = "", expressionText = "";
    private boolean scientific = false, light = false, degree = true;
    private final ArrayList<String> history = new ArrayList<>();
    private final DecimalFormat fmt = new DecimalFormat("0.##########");
    private int bg, panel, fg, muted, accent, keyBg;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        light = getPreferences(0).getBoolean("light", false);
        input = getPreferences(0).getString("input", "");
        String saved = getPreferences(0).getString("history", "");
        if (!saved.isEmpty()) history.addAll(Arrays.asList(saved.split("\\n")));
        render();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private void colors() {
        bg = light ? 0xFFF4F5F8 : 0xFF101114;
        panel = light ? 0xFFFFFFFF : 0xFF1B1D23;
        fg = light ? 0xFF17191F : 0xFFF5F6FA;
        muted = light ? 0xFF777D89 : 0xFF9DA3B0;
        accent = 0xFFFF9F32;
        keyBg = light ? 0xFFE8EAF0 : 0xFF292C34;
    }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView label(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); return t;
    }

    private void render() {
        colors();
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(15), dp(10), dp(15), dp(10)); root.setBackgroundColor(bg); setContentView(root);
        LinearLayout header = new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(48)));
        TextView title = label("Muntasir Calculated", 20, fg); title.setGravity(Gravity.CENTER_VERTICAL);
        title.setTypeface(null, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, -1, 1));
        TextView theme = label(light ? "☾" : "☀", 23, accent);
        header.addView(theme, new LinearLayout.LayoutParams(dp(48), -1));
        theme.setOnClickListener(v -> { light = !light; getPreferences(0).edit().putBoolean("light", light).apply(); render(); });

        LinearLayout screen = new LinearLayout(this); screen.setOrientation(1);
        screen.setGravity(Gravity.BOTTOM | Gravity.RIGHT); screen.setPadding(dp(12), dp(10), dp(12), dp(12));
        screen.setBackground(shape(panel, 20));
        LinearLayout.LayoutParams screenParams = new LinearLayout.LayoutParams(-1, 0, 1);
        screenParams.setMargins(0, dp(8), 0, dp(8)); root.addView(screen, screenParams);
        expression = label(expressionText, 15, muted); expression.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        screen.addView(expression, new LinearLayout.LayoutParams(-1, dp(32)));
        display = label(input.isEmpty() ? "0" : input, 36, fg);
        display.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL); display.setSingleLine(true);
        screen.addView(display, new LinearLayout.LayoutParams(-1, dp(68)));

        LinearLayout modes = new LinearLayout(this); root.addView(modes, new LinearLayout.LayoutParams(-1, dp(42)));
        TextView mode = label(scientific ? "SCIENTIFIC" : "BASIC", 13, accent); mode.setTypeface(null, Typeface.BOLD);
        modes.addView(mode, new LinearLayout.LayoutParams(0, -1, 1));
        mode.setOnClickListener(v -> { scientific = !scientific; render(); });
        TextView hist = label("HISTORY", 13, muted); modes.addView(hist, new LinearLayout.LayoutParams(dp(86), -1));
        hist.setOnClickListener(v -> showHistory());
        TextView angle = label(degree ? "DEG" : "RAD", 13, muted); modes.addView(angle, new LinearLayout.LayoutParams(dp(55), -1));
        angle.setOnClickListener(v -> { degree = !degree; render(); });

        keys = new LinearLayout(this); keys.setOrientation(LinearLayout.VERTICAL);
        root.addView(keys, new LinearLayout.LayoutParams(-1, -2));
        if (scientific) {
            addRow("sin", "cos", "tan", "log", "ln");
            addRow("√", "x²", "π", "(", ")");
            addRow("7", "8", "9", "÷", "⌫");
            addRow("4", "5", "6", "×", "AC");
            addRow("1", "2", "3", "−", "%");
            addRow("±", "0", ".", "+", "=");
        } else {
            addRow("AC", "⌫", "%", "÷");
            addRow("7", "8", "9", "×");
            addRow("4", "5", "6", "−");
            addRow("1", "2", "3", "+");
            addRow("±", "0", ".", "=");
        }
    }

    private void addRow(String... values) {
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
        keys.addView(row, new LinearLayout.LayoutParams(-1, dp(60)));
        for (String value : values) {
            TextView key = label(value, value.length() > 2 ? 14 : 20, fg);
            int color = value.equals("=") ? accent : isOperator(value) ? panel : keyBg;
            key.setBackground(shape(color, 15));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(52), 1);
            p.setMargins(dp(3), dp(3), dp(3), dp(3)); row.addView(key, p);
            key.setOnClickListener(v -> press(value));
        }
    }
    private boolean isOperator(String s) {
        return Arrays.asList("AC","⌫","%","÷","×","−","+","=","sin","cos","tan","log","ln","√","x²").contains(s);
    }

    private void press(String s) {
        try {
            if (s.equals("AC")) { input = ""; expressionText = ""; }
            else if (s.equals("⌫")) { if (!input.isEmpty()) input = input.substring(0, input.length()-1); }
            else if (s.equals("=")) {
                double result = new Parser(input, degree).parse();
                if (Double.isNaN(result) || Double.isInfinite(result)) throw new IllegalArgumentException();
                String answer = fmt.format(result);
                expressionText = input + " =";
                history.add(0, expressionText + " " + answer);
                if (history.size() > 50) history.remove(history.size()-1);
                saveHistory(); input = answer;
            } else if (s.equals("±")) {
                if (!input.isEmpty()) input = input.startsWith("-") ? input.substring(1) : "-" + input;
            } else if (Arrays.asList("sin","cos","tan","log","ln","√","x²").contains(s)) {
                if (input.isEmpty()) return;
                String fn = s.equals("√") ? "sqrt" : s.equals("x²") ? "square" : s;
                input = fn + "(" + input + ")";
            } else if (s.equals("π")) input += "pi";
            else if (s.equals("e")) input += "e";
            else input += s.equals("÷") ? "/" : s.equals("×") ? "*" : s.equals("−") ? "-" : s;
        } catch (Exception ex) { expressionText = "Invalid expression"; input = ""; }
        getPreferences(0).edit().putString("input", input).apply();
        render();
    }

    private void saveHistory() {
        StringBuilder b = new StringBuilder();
        for (String h : history) { if (b.length() > 0) b.append("\\n"); b.append(h); }
        getPreferences(0).edit().putString("history", b.toString()).apply();
    }
    private void showHistory() {
        StringBuilder b = new StringBuilder();
        for (String h : history) b.append(h).append("\\n");
        new AlertDialog.Builder(this).setTitle("Calculation History")
            .setMessage(b.length() == 0 ? "No history yet" : b.toString())
            .setPositiveButton("Close", null)
            .setNeutralButton("Clear", (d,w) -> { history.clear(); saveHistory(); }).show();
    }

    private static class Parser {
        private final String s; private int p = 0; private final boolean deg;
        Parser(String input, boolean degrees) { s = input.replace(" ", ""); deg = degrees; }
        double parse() { if (s.isEmpty()) throw new IllegalArgumentException(); double v = expression(); if (p != s.length()) throw new IllegalArgumentException(); return v; }
        boolean eat(char c) { if (p < s.length() && s.charAt(p) == c) { p++; return true; } return false; }
        double expression() { double v = term(); while (true) { if (eat('+')) v += term(); else if (eat('-')) v -= term(); else return v; } }
        double term() { double v = power(); while (true) { if (eat('*')) v *= power(); else if (eat('/')) v /= power(); else return v; } }
        double power() { double v = unary(); if (eat('^')) v = Math.pow(v, power()); return v; }
        double unary() { if (eat('+')) return unary(); if (eat('-')) return -unary(); double v = atom(); while (eat('%')) v /= 100.0; return v; }
        double atom() {
            if (eat('(')) { double v = expression(); if (!eat(')')) throw new IllegalArgumentException(); return v; }
            if (p < s.length() && (Character.isLetter(s.charAt(p)))) {
                int start = p; while (p < s.length() && Character.isLetter(s.charAt(p))) p++;
                String name = s.substring(start, p);
                if (name.equals("pi")) return Math.PI;
                if (name.equals("e")) return Math.E;
                if (!eat('(')) throw new IllegalArgumentException();
                double x = expression(); if (!eat(')')) throw new IllegalArgumentException();
                double a = deg ? Math.toRadians(x) : x;
                switch (name) {
                    case "sin": return Math.sin(a);
                    case "cos": return Math.cos(a);
                    case "tan": return Math.tan(a);
                    case "log": return Math.log10(x);
                    case "ln": return Math.log(x);
                    case "sqrt": return Math.sqrt(x);
                    case "square": return x*x;
                    default: throw new IllegalArgumentException();
                }
            }
            int start = p;
            while (p < s.length() && (Character.isDigit(s.charAt(p)) || s.charAt(p)=='.')) p++;
            if (start == p) throw new IllegalArgumentException();
            return Double.parseDouble(s.substring(start,p));
        }
    }
}
