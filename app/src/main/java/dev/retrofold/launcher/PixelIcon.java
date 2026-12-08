package dev.retrofold.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import java.util.Locale;

/** Original tiny bitmap-style symbols. No artwork extracted from other apps. */
final class PixelIcon extends View {
    static final int[] COLORS = {0xFF72F5CA,0xFFFF7BC8,0xFFA8A0FF,0xFFFFCA7C,0xFF85CAFF};
    private final Paint paint = new Paint();
    private final String[] pixels;
    private final int color;
    public PixelIcon(Context context) { this(context,"app",0,false); }
    PixelIcon(Context context, String label, int seed, boolean palm) {
        super(context);
        color = palm?0xFF294D3B:COLORS[Math.floorMod(seed, COLORS.length)];
        String name = label.toLowerCase(Locale.ROOT);
        if (name.contains("phone") || name.contains("dial")) pixels = new String[]{"1100000","1110000","0110000","0110011","0011111","0001110","0000000"};
        else if (name.contains("messag") || name.contains("chat") || name.contains("mail")) pixels = new String[]{"1111111","1000001","1011101","1000001","1111111","0011000","0010000"};
        else if (name.contains("camera") || name.contains("photo") || name.contains("gallery")) pixels = new String[]{"0011100","1111111","1000001","1001001","1010101","1001001","1111111"};
        else if (name.contains("map") || name.contains("nav")) pixels = new String[]{"0011100","0100010","0101010","0100010","0010100","0010100","0001000"};
        else if (name.contains("music") || name.contains("spotify")) pixels = new String[]{"0011110","0010010","0010010","0010010","1111110","1110110","0000000"};
        else if (name.contains("calendar")) pixels = new String[]{"0100010","1111111","1000001","1111111","1010101","1000001","1111111"};
        else if (name.contains("chrome") || name.contains("browser") || name.contains("internet") || name.contains("firefox")) pixels = new String[]{"0011100","0110110","1101011","1111111","1101011","0110110","0011100"};
        else pixels = monogram(label);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private static String[] monogram(String label) {
        // Each row is five bits; padded to the same seven-pixel canvas as the symbols.
        int[][] alphabet={
            {14,17,17,31,17,17,17},{30,17,17,30,17,17,30},{14,17,16,16,16,17,14},
            {30,17,17,17,17,17,30},{31,16,16,30,16,16,31},{31,16,16,30,16,16,16},
            {14,17,16,23,17,17,14},{17,17,17,31,17,17,17},{31,4,4,4,4,4,31},
            {7,2,2,2,18,18,12},{17,18,20,24,20,18,17},{16,16,16,16,16,16,31},
            {17,27,21,21,17,17,17},{17,25,25,21,19,19,17},{14,17,17,17,17,17,14},
            {30,17,17,30,16,16,16},{14,17,17,17,21,18,13},{30,17,17,30,20,18,17},
            {15,16,16,14,1,1,30},{31,4,4,4,4,4,4},{17,17,17,17,17,17,14},
            {17,17,17,17,17,10,4},{17,17,17,21,21,27,17},{17,17,10,4,10,17,17},
            {17,17,10,4,4,4,4},{31,1,2,4,8,16,31}
        };
        char first=label.isEmpty()?'?':Character.toUpperCase(label.charAt(0));
        int[] rows=first>='A'&&first<='Z'?alphabet[first-'A']:new int[]{14,17,1,2,4,0,4};
        String[] result=new String[7];
        for(int y=0;y<7;y++) {
            StringBuilder row=new StringBuilder("0");
            for(int x=4;x>=0;x--) row.append((rows[y]&(1<<x))!=0?'1':'0');
            result[y]=row.append('0').toString();
        }
        return result;
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float unit = Math.max(1, (float)Math.floor(Math.min(getWidth(), getHeight()) / 11f));
        float left = (getWidth() - unit * 7) / 2f;
        float top = (getHeight() - unit * 7) / 2f;
        paint.setColor(color);
        for (int y=0;y<7;y++) for (int x=0;x<7;x++) if (pixels[y].charAt(x)=='1')
            canvas.drawRect(left+x*unit,top+y*unit,left+(x+1)*unit,top+(y+1)*unit,paint);
    }
}
