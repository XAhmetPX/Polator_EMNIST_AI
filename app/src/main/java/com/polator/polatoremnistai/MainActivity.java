package com.polator.polatoremnistai;

import android.annotation.SuppressLint;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.MotionEvent;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity{

    /** Matrix'in kenar uzunluğu */
    public static final int GRID_SIZE = 28;
    /** Çizilen pixellerin parlaklık değerlerini tutan matrix */
    private final double[] matrix = new double[GRID_SIZE * GRID_SIZE];

    /** Çizim için fırça yarıçapı (pixel cinsinden) */
    private final double BRUSH_RADIUS = 2.0;
    /** Izgara açık mı? */
    private boolean gridOn = false;
    /** Ekrana çizilecek olan resim */
    private final Bitmap matrixBitmap = Bitmap.createBitmap(GRID_SIZE, GRID_SIZE, Bitmap.Config.ARGB_8888);


    /** Yapay zekanın tahmin ettiği sembol */
    private char aiGuess = ' ';

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        /*çökme yaşandığında sebebi kaydet. */
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            saveCrashLog(throwable);
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        });

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        setViews();

        checkCrashLog();
    }

    /** Ekrana benim yerleştirdiğim buton, ekran gibi nesnelerin görevlerini tanımlar. */
    @SuppressLint("ClickableViewAccessibility")
    private void setViews(){

        android.widget.ImageView matrixView = findViewById(R.id.matrix);
        matrixView.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if(action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE) return false;

            int width = v.getWidth(), height = v.getHeight();

            if(width > 0 && height > 0){
                //ImageView'de sol üst köşe orijin
                float x = event.getX(), y = event.getY();

                float pxX = Math.max(0f, Math.min(1f, x / width)) * GRID_SIZE;
                float pxY = Math.max(0f, Math.min(1f, y / height)) * GRID_SIZE;

                updateTouch(pxX, pxY);
                updateBitmap();
                drawMatrixToImageView(matrixView);
            }

            if(action == MotionEvent.ACTION_DOWN) v.performClick();

            return true;
        });

        com.google.android.material.button.MaterialButton btnClear = findViewById(R.id.btn_clear);
        btnClear.setOnClickListener(v -> {
            java.util.Arrays.fill(matrix, 0.0);
            updateBitmap();
            drawMatrixToImageView(matrixView);
        });
    }

    public boolean isDarkMode(){
        int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
    }

    private void drawMatrixToImageView(ImageView imgView){
        if(imgView.getDrawable() == null){
            android.graphics.drawable.BitmapDrawable drawable =
                    new android.graphics.drawable.BitmapDrawable(getResources(), matrixBitmap);
            drawable.setFilterBitmap(false);
            drawable.setAntiAlias(false);
            imgView.setImageDrawable(drawable);
        }
        else{
            imgView.invalidate();
        }
    }

    private void updateTouch(float pxX, float pxY){
        for(int y = (int)(pxY - BRUSH_RADIUS); y <= (int)(pxY + BRUSH_RADIUS); y++){
            for(int x = (int)(pxX - BRUSH_RADIUS); x <= (int)(pxX + BRUSH_RADIUS); x++){
                //konum sınırlar içinde değil ise geç
                if(!(x >= 0 && x < GRID_SIZE && y >= 0 && y < GRID_SIZE)) continue;

                double dx = x - pxX;
                double dy = y - pxY;
                double distance = Math.hypot(dx, dy);

                //konum, tıklama merkezinden fırça yarı çapından uzaksa atla
                if(distance > BRUSH_RADIUS) continue;

                double density = 1.0 - (distance / BRUSH_RADIUS);
                matrix[y * GRID_SIZE + x] = Math.max(matrix[y * GRID_SIZE + x], density);
            }
        }
    }

    private void updateBitmap(){
        for(int i = 0; i < matrix.length; i++){
            int x = i % GRID_SIZE;
            int y = i / GRID_SIZE;
            int tint = (int)(matrix[i] * 255.0);

            if(!isDarkMode()) tint = 255 - tint;

            matrixBitmap.setPixel(x, y, Color.argb(255, tint, tint, tint));
        }
    }

    private void saveCrashLog(Throwable throwable){
        try{
            //Hata mesajını ve StackTrace'i (satır numaralarını) string'e çeviriyoruz
            String logPath = getApplicationContext().getCacheDir() + "/Game_Error";
            java.io.FileWriter fw = new java.io.FileWriter(logPath, false);
            java.io.PrintWriter pw = new java.io.PrintWriter(fw);

            throwable.printStackTrace(pw);
            pw.close();
            fw.close();
        }catch(Exception ignored){}
    }

    private void checkCrashLog(){
        java.io.File errorFile = new java.io.File(getCacheDir(), "Game_Error");

        if(errorFile.exists()){
            StringBuilder errorText = new StringBuilder();
            try{
                java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(errorFile));
                String line;

                while((line = br.readLine()) != null)
                    errorText.append(line).append("\n");

                br.close();

            }catch(Exception ignored){}

            new android.app.AlertDialog.Builder(this)
                    .setTitle("The game crashed the last time!")
                    .setMessage(errorText.toString())
                    .setCancelable(false) //Kullanıcı ekrana rastgele basıp kapatamasın
                    .setPositiveButton("I copied the error code, delete it.",
                            (dialog, which) -> errorFile.delete())
                    .show();
        }
    }
}