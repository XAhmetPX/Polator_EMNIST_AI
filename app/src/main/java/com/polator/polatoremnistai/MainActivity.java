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

import com.polator.polatoremnistai.PolatorAI.PolatorMLP;

public class MainActivity extends AppCompatActivity{

    /**kare resmin genişliği-yükseliği. */
    public static final int INPUT_IMAGE_SIZE = 28;
    public static final int INPUT_SIZE = INPUT_IMAGE_SIZE*INPUT_IMAGE_SIZE;
    public static final int OUTPUT_SIZE = 54;

    /** Matrix'in kenar uzunluğu */
    public static final int GRID_SIZE = INPUT_IMAGE_SIZE;
    /** Çizilen pixellerin parlaklık değerlerini tutan matrix */
    private final double[] matrix = new double[INPUT_SIZE];

    /** Ekrana çizilecek olan resim */
    private final Bitmap matrixBitmap = Bitmap.createBitmap(GRID_SIZE, GRID_SIZE, Bitmap.Config.ARGB_8888);

    //CG'ı yormamak için
    private final double[] centeredMatrix = new double[INPUT_SIZE];

    private PolatorMLP AI;

    /** Yapay zekanın tahmin ettiği sembol */
    private char aiGuess = ' ';

    @Override
    protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);

        /* Çökme yaşandığında sebebi kaydet. */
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

        //yapay zekayı yükle
        AI = new PolatorMLP(INPUT_SIZE, 512, 256, OUTPUT_SIZE);
        AI.load(getResources().openRawResource(R.raw.polator_brain));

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

        android.widget.TextView tvAIGuess = findViewById(R.id.ai_guess);

        com.google.android.material.button.MaterialButton btnSubmit = findViewById(R.id.btn_submit);
        btnSubmit.setOnClickListener(v -> {
            //tahmini al
            int guess = AI.guess(getMatrix());
            if(guess == -1) return;

            aiGuess = getCharValue(guess);
            String newText = getString(R.string.ai_guess) + " " + aiGuess;
            tvAIGuess.setText(newText);
        });

        com.google.android.material.button.MaterialButton btnClear = findViewById(R.id.btn_clear);
        btnClear.setOnClickListener(v -> {
            java.util.Arrays.fill(matrix, 0.0);
            tvAIGuess.setText(getString(R.string.ai_guess));
            updateBitmap();
            drawMatrixToImageView(matrixView);
        });
    }

    /** Cihaz karanlık modda mı? */
    public boolean isDarkMode(){
        int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Bitmap'i verilen imgView'i basar. */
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

    /** 0 - GRID_SIZE aralığındaki dokunma konumuna göre matrix'i boyar. */
    private void updateTouch(float pxX, float pxY){
        /* Çizim için fırça yarıçapı (pixel cinsinden) */
        double BRUSH_RADIUS = 2.0;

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

    /** Bitmap'in pixellerinin günceller. */
    private void updateBitmap(){
        for(int i = 0; i < matrix.length; i++){
            int x = i % GRID_SIZE;
            int y = i / GRID_SIZE;
            int tint = (int)(matrix[i] * 255.0);

            if(!isDarkMode()) tint = 255 - tint;

            matrixBitmap.setPixel(x, y, Color.argb(255, tint, tint, tint));
        }
    }

    /** Matrix'i çizim ağırlığına göre çizimi ortalayarak döndürür */
    public double[] getMatrix(){
        int minX = GRID_SIZE, maxX = -1, minY = GRID_SIZE, maxY = -1;

        //Sınır kutusu koordinatlarını bul
        for(int y = 0; y < GRID_SIZE; y++){
            for(int x = 0; x < GRID_SIZE; x++){
                //aşırı hafif renkleri dahil etme
                if(matrix[y * GRID_SIZE + x] < 0.05) continue;

                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
            }
        }

        //eğer ekranda hiçbir şey çizili değil ise boş matrix döndür
        if(maxX == -1) return new double[INPUT_SIZE];

        int boxW = maxX - minX + 1;
        int boxH = maxY - minY + 1;

        //en-boy oranını koruyarak 20x20 kutusuna sığacak hedef boyutları hesapla
        int targetW, targetH;
        if(boxW > boxH){
            targetW = 20;
            targetH = (int)Math.round(boxH * 1.0 / boxW * 20);
            if(targetH < 1) targetH = 1;
        }
        else{
            targetH = 20;
            targetW = (int)Math.round(boxW * 1.0 / boxH * 20);
            if(targetW < 1) targetW = 1;
        }

        //Bilinear İnterpolasyon ile harfi yumuşatarak yeniden ölçeklendir (EMNIST böyle yapıyormuş)
        double[] resizedBox = new double[targetH * targetW];
        for(int y = 0; y < targetH; y++){
            for(int x = 0; x < targetW; x++){
                double srcX = minX + (x * 1.0 / targetW) * boxW;
                double srcY = minY + (y * 1.0 / targetH) * boxH;

                int x0 = (int)Math.floor(srcX);
                int x1 = Math.min(x0 + 1, maxX);
                int y0 = (int)Math.floor(srcY);
                int y1 = Math.min(y0 + 1, maxY);

                double dx = srcX - x0;
                double dy = srcY - y0;

                //4 piksel komşuluğundan pürüzsüz gri ton geçişi hesaplama
                resizedBox[y * targetW + x] =
                        (1 - dx) * (1 - dy) * matrix[y0 * GRID_SIZE + x0]
                        + dx * (1 - dy) * matrix[y0 * GRID_SIZE + x1]
                        + (1 - dx) * dy * matrix[y1 * GRID_SIZE + x0]
                        + dx * dy * matrix[y1 * GRID_SIZE + x1];
            }
        }

        //28x28'lik boş bir matrisin tam ortasına bu 20x20'lik resmi yerleştir
        java.util.Arrays.fill(centeredMatrix, 0.0); //temizle
        int startX = (GRID_SIZE - targetW) / 2;
        int startY = (GRID_SIZE - targetH) / 2;

        for(int y = 0; y < targetH; y++)
            for(int x = 0; x < targetW; x++)
                centeredMatrix[(startY + y) * GRID_SIZE + (startX + x)] = resizedBox[y * targetW + x];

        //kütle merkezi ile hassas kaydırma yap
        double sumX = 0, sumY = 0, totalMass = 0;
        for(int y = 0; y < GRID_SIZE; y++){
            for(int x = 0; x < GRID_SIZE; x++){
                double val = centeredMatrix[y * GRID_SIZE + x];
                totalMass += val;
                sumX += x * val;
                sumY += y * val;
            }
        }

        double[] finalMatrix = new double[INPUT_SIZE];
        if(totalMass == 0) return finalMatrix;

        int cx = (int) Math.round(sumX / totalMass);
        int cy = (int) Math.round(sumY / totalMass);
        int shiftX = (GRID_SIZE / 2) - cx;
        int shiftY = (GRID_SIZE / 2) - cy;

        for(int y = 0; y < GRID_SIZE; y++){
            for(int x = 0; x < GRID_SIZE; x++){
                int newY = y + shiftY;
                int newX = x + shiftX;

                if(newY >= 0 && newY < GRID_SIZE && newX >= 0 && newX < GRID_SIZE)
                    finalMatrix[newY * GRID_SIZE + newX] = centeredMatrix[y * GRID_SIZE + x];
            }
        }

        return finalMatrix;
    }

    /** Yapay zekanın tahmin ettiği numarayı karaktere dönüştürür */
    public char getCharValue(int label){
        switch(label){
            case 0: return '0'; case 1: return '1'; case 2: return '2'; case 3: return '3'; case 4: return '4';
            case 5: return '5'; case 6: return '6'; case 7: return '7'; case 8: return '8'; case 9: return '9';

            case 10: return 'A'; case 11: return 'B'; case 12: return 'C'; case 13: return 'D'; case 14: return 'E';
            case 15: return 'F'; case 16: return 'G'; case 17: return 'H'; case 18: return 'I'; case 19: return 'J';
            case 20: return 'K'; case 21: return 'L'; case 22: return 'M'; case 23: return 'N'; case 24: return 'O';
            case 25: return 'P'; case 26: return 'Q'; case 27: return 'R'; case 28: return 'S'; case 29: return 'T';
            case 30: return 'U'; case 31: return 'V'; case 32: return 'W'; case 33: return 'X'; case 34: return 'Y';
            case 35: return 'Z';

            case 36: return 'a'; case 37: return 'b'; case 38: return 'd'; case 39: return 'e'; case 40: return 'f';
            case 41: return 'g'; case 42: return 'h'; case 43: return 'n'; case 44: return 'q'; case 45: return 'r';
            case 46: return 't';

            case 47: return 'Ç'; //Ç ve ç tek nöron
            case 48: return 'Ğ'; //Ğ
            case 49: return 'Ö'; //Ö ve ö tek nöron
            case 50: return 'Ş'; //Ş ve ş tek nöron
            case 51: return 'Ü'; //Ü ve ü tek nöron
            case 52: return 'İ'; //İ ve i tek nöron (Noktalı olan grup)
            case 53: return 'ğ'; //ğ

            default: return ' ';
        }
    }

    /** Verilen hatayı "Game_Error" dosyasına kaydeder. */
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

    /** "Game_Error" dosyasını (varsa) kontrol eder, içindeki hatayı kullanıcıya gösterir. */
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