package com.exofy.smarttype;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.SparseArray;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The keyboard itself: draws the keys and turns touches into typing. Keys act on touch-down, so fast taps are never missed. */
public class KeyboardView extends View {

    public interface Listener {
        void onChar(String s);
        void onDelete();
        void onSpace();
        void onEnter();
    }

    public static final int OFF = 0, ONCE = 1, CAPS = 2;
    public static final int LAYER_ABC = 0, LAYER_NUM = 1, LAYER_SYM = 2;

    private static final int K_CHAR = 0, K_SPACE = 2, K_ENTER = 3, K_SHIFT = 4, K_BACK = 5, K_LAYER = 6, K_GAP = 7;

    private static final String[][][] LAYOUTS = {
        {   // letters
            "q w e r t y u i o p".split(" "),
            "<half> a s d f g h j k l <half>".split(" "),
            "SHIFT z x c v b n m BACK".split(" "),
            "123 , SPACE . RET".split(" ")
        },
        {   // numbers
            "1 2 3 4 5 6 7 8 9 0".split(" "),
            "- / : ; ( ) \u20B1 & @ \"".split(" "),
            "#+= . , ? ! ' BACK".split(" "),
            "ABC , SPACE . RET".split(" ")
        },
        {   // symbols
            "[ ] { } # % ^ * + =".split(" "),
            "_ \\ | ~ < > \u20AC \u00A3 $ \u2022".split(" "),
            "123 . , ? ! ' BACK".split(" "),
            "ABC , SPACE . RET".split(" ")
        }
    };

    private static final class Key {
        String code;
        int kind;
        float weight;
        boolean down;
        final RectF r = new RectF();
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SparseArray<Key> pointers = new SparseArray<>();
    private final List<List<Key>> rows = new ArrayList<>();

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shiftPath = new Path();
    private final Path capsLine = new Path();
    private final Path backPath = new Path();
    private final RectF tmp = new RectF();

    private Listener listener;
    private int layer = LAYER_ABC;
    private int shift = OFF;
    private long lastShiftTap;
    private String enterLabel = "return";
    private boolean preview = true, haptics = false;
    private float letterSp = 22f;
    private Key previewKey;

    private int cDeck, cKey, cFn, cPress, cEdge, cAccent, cOnAccent, cFg, cMuted;

    private final Runnable repeatTask = new Runnable() {
        @Override public void run() {
            if (listener != null) listener.onDelete();
            handler.postDelayed(this, 55);
        }
    };

    public KeyboardView(Context c) {
        super(c);
        text.setTextAlign(Paint.Align.CENTER);
        icon.setStrokeCap(Paint.Cap.ROUND);
        icon.setStrokeJoin(Paint.Join.ROUND);

        shiftPath.moveTo(12, 3); shiftPath.lineTo(3, 12); shiftPath.lineTo(8, 12); shiftPath.lineTo(8, 19);
        shiftPath.lineTo(16, 19); shiftPath.lineTo(16, 12); shiftPath.lineTo(21, 12); shiftPath.close();
        capsLine.moveTo(8, 22.5f); capsLine.lineTo(16, 22.5f);
        backPath.moveTo(9, 5); backPath.lineTo(21, 5); backPath.lineTo(21, 19); backPath.lineTo(9, 19);
        backPath.lineTo(2, 12); backPath.close();
        backPath.moveTo(12, 9); backPath.lineTo(18, 15); backPath.moveTo(18, 9); backPath.lineTo(12, 15);

        setStyle(true, "m", true, false);
    }

    /* ---------- settings from the service ---------- */

    public void setListener(Listener l) { listener = l; }

    public void setStyle(boolean dark, String size, boolean showPreview, boolean vibrate) {
        if (dark) {
            cDeck = 0xFF1B1C1F; cKey = 0xFF45474D; cFn = 0xFF2E3035; cPress = 0xFF6A6D75; cEdge = 0xFF08090A;
            cAccent = 0xFF7AA7F7; cOnAccent = 0xFF0B1426; cFg = 0xFFF2F3F5; cMuted = 0xFF9A9FA7;
        } else {
            cDeck = 0xFFE4E6EA; cKey = 0xFFFFFFFF; cFn = 0xFFC5C9D0; cPress = 0xFFB4B9C2; cEdge = 0xFF9BA0A8;
            cAccent = 0xFF1F5FD0; cOnAccent = 0xFFFFFFFF; cFg = 0xFF15171A; cMuted = 0xFF656B73;
        }
        letterSp = size.equals("s") ? 19f : size.equals("l") ? 26f : 22f;
        boolean relayout = showPreview != preview;
        preview = showPreview;
        haptics = vibrate;
        if (relayout) requestLayout();
        build();
        invalidate();
    }

    public int getShift() { return shift; }

    public void setShift(int s) {
        if (s == shift) return;
        shift = s;
        invalidate();
    }

    public void setLayer(int l) {
        layer = l;
        cancelTouches();
        build();
        invalidate();
    }

    public void setEnterLabel(String s) {
        if (s.equals(enterLabel)) return;
        enterLabel = s;
        invalidate();
    }

    public void cancelTouches() {
        handler.removeCallbacks(repeatTask);
        for (int i = 0; i < pointers.size(); i++) pointers.valueAt(i).down = false;
        pointers.clear();
        previewKey = null;
        invalidate();
    }

    /* ---------- layout ---------- */

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }

    private float stripH() { return preview ? dp(46) : 0; }
    private float keyH() { return dp(48); }
    private float rowGap() { return dp(9); }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int h = (int) (stripH() + dp(5) + 4 * keyH() + 3 * rowGap() + dp(8));
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        build();
    }

    private Key make(String t) {
        Key k = new Key();
        k.code = t;
        k.weight = 1f;
        switch (t) {
            case "<half>": k.kind = K_GAP; k.weight = 0.5f; break;
            case "SHIFT": k.kind = K_SHIFT; k.weight = 1.4f; break;
            case "BACK": k.kind = K_BACK; k.weight = 1.4f; break;
            case "SPACE": k.kind = K_SPACE; k.weight = 5f; break;
            case "RET": k.kind = K_ENTER; k.weight = 2f; break;
            case "123": case "#+=": case "ABC": k.kind = K_LAYER; k.weight = 1.4f; break;
            default: k.kind = K_CHAR;
        }
        return k;
    }

    private void build() {
        rows.clear();
        float w = getWidth();
        if (w <= 0) return;
        float padX = dp(4), gap = dp(5);
        float y = stripH() + dp(5);
        for (String[] def : LAYOUTS[layer]) {
            List<Key> row = new ArrayList<>();
            float total = 0;
            for (String t : def) {
                Key k = make(t);
                row.add(k);
                total += k.weight;
            }
            float avail = w - 2 * padX - gap * (row.size() - 1);
            float x = padX;
            for (Key k : row) {
                float kw = avail * k.weight / total;
                k.r.set(x, y, x + kw, y + keyH());
                x += kw + gap;
            }
            rows.add(row);
            y += keyH() + rowGap();
        }
    }

    private Key keyAt(float x, float y) {
        if (rows.isEmpty()) return null;
        if (y < rows.get(0).get(0).r.top - dp(6)) return null;
        List<Key> best = null;
        float bestD = Float.MAX_VALUE;
        for (List<Key> row : rows) {
            RectF r = row.get(0).r;
            float dy = y < r.top ? r.top - y : y > r.bottom ? y - r.bottom : 0;
            if (dy < bestD) { bestD = dy; best = row; }
        }
        Key found = null;
        float fx = Float.MAX_VALUE;
        for (Key k : best) {
            if (k.kind == K_GAP) continue;
            float dx = x < k.r.left ? k.r.left - x : x > k.r.right ? x - k.r.right : 0;
            if (dx < fx) { fx = dx; found = k; }
        }
        return found;
    }

    /* ---------- drawing ---------- */

    private String label(Key k) {
        return (layer == LAYER_ABC && shift != OFF) ? k.code.toUpperCase(Locale.ROOT) : k.code;
    }

    private void drawText(Canvas c, String s, RectF r, float size, int color, boolean bold) {
        text.setTextSize(size);
        text.setColor(color);
        text.setFakeBoldText(bold);
        float ty = r.centerY() - (text.descent() + text.ascent()) / 2f;
        c.drawText(s, r.centerX(), ty, text);
    }

    private void drawIcon(Canvas c, Path p, RectF r, int color, boolean filled) {
        float size = dp(22);
        c.save();
        c.translate(r.centerX() - size / 2f, r.centerY() - size / 2f);
        float s = size / 24f;
        c.scale(s, s);
        icon.setColor(color);
        icon.setStrokeWidth(1.8f);
        icon.setStyle(filled ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
        c.drawPath(p, icon);
        c.restore();
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(cDeck);
        float rad = dp(6);
        for (List<Key> row : rows) {
            for (Key k : row) {
                if (k.kind == K_GAP) continue;
                boolean fn = k.kind == K_SHIFT || k.kind == K_BACK || k.kind == K_LAYER;
                boolean shiftOn = k.kind == K_SHIFT && shift != OFF;
                int bg = k.kind == K_ENTER ? cAccent : shiftOn ? cFg : fn ? cFn : cKey;
                if (k.down) bg = k.kind == K_ENTER ? cAccent : cPress;
                fill.setColor(cEdge);
                tmp.set(k.r.left, k.r.top + dp(1), k.r.right, k.r.bottom + dp(1));
                c.drawRoundRect(tmp, rad, rad, fill);
                fill.setColor(bg);
                c.drawRoundRect(k.r, rad, rad, fill);
                if (k.down && k.kind == K_ENTER) {
                    fill.setColor(0x33000000);
                    c.drawRoundRect(k.r, rad, rad, fill);
                }

                switch (k.kind) {
                    case K_SHIFT:
                        drawIcon(c, shiftPath, k.r, shiftOn ? cDeck : cFg, shift == CAPS);
                        if (shift == CAPS) drawIcon(c, capsLine, k.r, cDeck, false);
                        break;
                    case K_BACK:
                        drawIcon(c, backPath, k.r, cFg, false);
                        break;
                    case K_SPACE:
                        drawText(c, "space", k.r, sp(15), cMuted, false);
                        break;
                    case K_ENTER:
                        drawText(c, enterLabel, k.r, sp(16), cOnAccent, true);
                        break;
                    case K_LAYER:
                        drawText(c, k.code, k.r, sp(16), cFg, true);
                        break;
                    default:
                        drawText(c, label(k), k.r, sp(letterSp), cFg, false);
                }
            }
        }

        if (preview && previewKey != null && previewKey.kind == K_CHAR) {
            RectF kr = previewKey.r;
            float bw = Math.max(kr.width() * 1.35f, dp(52));
            float bh = dp(46);
            float left = Math.max(0, Math.min(kr.centerX() - bw / 2f, getWidth() - bw));
            float bottom = kr.top - dp(3);
            float top = bottom - bh;
            if (top < 0) { top = 0; bottom = bh; }
            tmp.set(left, top, left + bw, bottom);
            fill.setColor(cEdge);
            c.drawRoundRect(tmp.left - dp(1), tmp.top - dp(1), tmp.right + dp(1), tmp.bottom + dp(1), dp(9), dp(9), fill);
            fill.setColor(cKey);
            c.drawRoundRect(tmp, dp(8), dp(8), fill);
            drawText(c, label(previewKey), tmp, sp(28), cFg, false);
        }
    }

    /* ---------- touch ---------- */

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int i = e.getActionIndex();
                Key k = keyAt(e.getX(i), e.getY(i));
                if (k != null) press(e.getPointerId(i), k);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                release(e.getPointerId(e.getActionIndex()));
                return true;
            case MotionEvent.ACTION_CANCEL:
                cancelTouches();
                return true;
            default:
                return true;
        }
    }

    private void press(int id, Key k) {
        if (haptics) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);

        if (k.kind == K_SHIFT) {
            long now = SystemClock.uptimeMillis();
            if (shift == CAPS) shift = OFF;
            else if (now - lastShiftTap < 350) shift = CAPS;
            else shift = (shift == OFF) ? ONCE : OFF;
            lastShiftTap = now;
            invalidate();
            return;
        }
        if (k.kind == K_LAYER) {
            setLayer(k.code.equals("123") ? LAYER_NUM : k.code.equals("#+=") ? LAYER_SYM : LAYER_ABC);
            return;
        }

        k.down = true;
        pointers.put(id, k);
        if (k.kind == K_CHAR) previewKey = k;
        invalidate();
        if (listener == null) return;

        switch (k.kind) {
            case K_BACK:
                listener.onDelete();
                handler.removeCallbacks(repeatTask);
                handler.postDelayed(repeatTask, 400);
                break;
            case K_SPACE:
                listener.onSpace();
                if (layer != LAYER_ABC) setLayer(LAYER_ABC);
                break;
            case K_ENTER:
                listener.onEnter();
                break;
            default: {
                String s = label(k);
                if (shift == ONCE && layer == LAYER_ABC) shift = OFF;
                listener.onChar(s);
            }
        }
    }

    private void release(int id) {
        Key k = pointers.get(id);
        if (k == null) return;
        k.down = false;
        pointers.remove(id);
        if (k.kind == K_BACK) handler.removeCallbacks(repeatTask);
        if (previewKey == k) previewKey = null;
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelTouches();
        super.onDetachedFromWindow();
    }
}
