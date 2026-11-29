package com.polator.polatoremnistai.PolatorAI;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * PolatorMLP bir MLP (Multi-Layer Perceptron / Çok Katmanlı Algılayıcı) modelidir<br><br>
 *
 * MLP nedir?<br>
 * KNN'in aksine MLP gerçekten "öğrenir": veri setini hafızasında tutup
 * girdiyle tek tek karşılaştırmaz, bunun yerine {@link #layers} içindeki ağırlıkları
 * ({@link Layer#weights}) ve sapma değerlerini ({@link Layer#bias}) eğitim sırasında yavaş yavaş
 * değiştirerek girdi ile doğru çıktı arasındaki ilişkiyi bu ağırlıkların içine sıkıştırır. Eğitim
 * bittiğinde artık veri setine ihtiyaç duymadan, sadece bu ağırlıklarla tahmin yapabilir (bu yüzden
 * {@link #save}/{@link #load} sadece ağırlıkları kaydedip yükler, veri setini değil).
 * <br><br>
 * Çalışma mantığı adım adım:<br><br>
 * 1: Model, aralarında {@link Layer#useRelu ReLU} aktivasyonu olan, birbirine bağlı
 * {@link #layers katmanlardan} oluşur (784 girdi &rarr; 512 &rarr; 256 &rarr; 54 çıktı). Her
 * katmandaki her nöron, bir önceki katmandaki tüm nöronlara bir {@link Layer#weights ağırlık} ile bağlıdır.
 * <br><br>
 * 2: {@link #feedForward} ile girdi (çizilen 28x28'lik düzleştirilmiş matrix) katman katman ileri
 * beslenir ({@link Layer#forwardPropagation}), en sonda {@link #softmax} ile ham skorlar (logit)
 * toplamı 1 olan bir olasılık dağılımına çevrilir. {@link #guess} bu dağılımdaki en yüksek
 * olasılığa sahip sınıfı döndürür.
 * <br><br>
 * 3: Eğitim sırasında ({@link #learn}) modelin tahmini ile olması gereken cevap (hedef/target)
 * karşılaştırılır, aradaki hata çıktı katmanından girdi katmanına doğru geriye yayılır
 * (backpropagation) ve her ağırlık/sapma bu hatayı azaltacak yönde ufak ufak güncellenir
 * (gradient descent). Bu işlem binlerce/milyonlarca örnek için tekrar edilince model zamanla
 * doğru cevaba yaklaşmayı öğrenir.
 * <br><br>
 * KNN ile kıyaslandığında MLP'nin tahmin anı çok daha hızlıdır (veri setiyle tek tek karşılaştırma
 * yapmaz, sadece birkaç matris çarpımı yapar) ama eğitilmesi zaman alır ve eğitim mantığının
 * (backpropagation'ın) doğru kurulması gerekir; yanlış kurulursa model hiçbir zaman öğrenmez.
 */
public class PolatorMLP{

    /**modelin çıktı sayısı, yani model çıktı olarak sadece {@code a}, {@code b} ve {@code c} harfini döndürebiliyorsa {@code OUTPUT_SIZE} = 3 olur.*/
    public final int OUTPUT_SIZE;
    /**Girdi uzunluğu */
    public final int INPUT_SIZE;
    /**modelin versiyon numarası, sinir ağı katmanları değiştiğinde sıkıntı çıkmaması için.*/
    private static final int VERSION = 6;
    /**modelin sinir ağı katmanlarının tutulduğu dize. */
    private final Layer[] layers;

    /** @param layerSizes MLP'in katmanları.
     * {@code INPUT LAYER, INTERMEDATE LAYER, INTERMEDATE LAYER, ... , OUTPUT LAYER} şekllinde
     */
    public PolatorMLP(int... layerSizes){
        INPUT_SIZE = layerSizes[0];
        OUTPUT_SIZE = layerSizes[layerSizes.length-1];
        //length-1'in sebebi input size diye bir katman olmayacak, o "katman" değerlerini kullanıcı double[] input ile girecek
        layers = new Layer[layerSizes.length-1];

        //sırayla katmanları oluştur
        for(int i = 0; i < layers.length; i++){
            //ara katman mı, yoksa çıktı katmanı mı?
            boolean isLastLayer = (i == layers.length - 1);

            //katmanı üret
            layers[i] = new Layer(layerSizes[i], layerSizes[i + 1], !isLastLayer);
        }
    }


    /**Modelin beynini(ağırlıkları) verilen OutputSteam'a kaydeder. */
    public void save(OutputStream outputStream){
        try(DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(outputStream))){
            //önce versiyonu yaz(okuma esnasında direkt versiyon kontrolü yapabilmek için)
            dos.writeInt(VERSION);

            //eski vesiyon değilse (kendi eski versiyonlarım için)
            if(VERSION > 5){
                //doğrulama amacıyla input ve output size'ı da kaydet
                dos.writeShort(INPUT_SIZE);
                dos.writeShort(OUTPUT_SIZE);
            }

            //katman ağırlıklarını kaydet
            for(Layer layer : layers) layer.save(dos);

            //buffer'da veri kalmaması için her şeyi boşaltmasını söyle
            dos.flush();

            System.out.println("PolatorAI's brain successfully saved");
        }catch(IOException e){e.printStackTrace();}
    }

    /**Modelin beynini(ağırlıklarını) verilen InputSteam'den yükler. */
    public void load(InputStream inputStream){
        try(DataInputStream dis = new DataInputStream(new BufferedInputStream(inputStream))){
            //versiyonu oku
            int fileVersion = dis.readInt();

            //eğer versiyon farklı ise hata fırlat
            if(fileVersion != VERSION)
                throw new IOException("ERROR: Unvalid file version!");

            //verisiyon eski değil ise(kendi eski versiyonlarım için)
            //doğrulama amacıyle input ve outpu size'ı yükle
            short inputSize = dis.readShort();
            short outputSize = dis.readShort();

            //farklı ise hata fırlat
            if(inputSize != INPUT_SIZE || outputSize != OUTPUT_SIZE)
                throw new IOException("ERROR: Unvalid OUTPUT/INPUT size!");


            //katmanların ağırlıklarını yüklemeleri için inputStream'ı onlara ver
            for(Layer layer : layers) layer.load(dis);

            System.out.println("PolatorAI's brain successfully loaded");
        }catch(IOException e){e.printStackTrace();}
    }

    /**
     * Yapay sinir ağlarında modelin ürettiği ham tahmin skorlarını (logitleri),
     * toplamları 1 olan ve 0 ile 1 arasında değişen anlamlı olasılık
     * dağılımlarına dönüştürür:<br>
     * 1) Önce en büyük değer bulunur.<br>
     * 2) Sayısal taşmayı önlemek için bütün değerlerden bu maksimum değer çıkarılır,
     * ardından üstel fonksiyon (e^x) uygulanarak elde edilen sonuçlar toplamlarına bölünerek normalize edilir.
     *
     * @param logits : softmax uygulanacak output dizesi
     * @return softmax uygulandıktan sonraki olasılık dağılımı
     */
    public double[] softmax(double[] logits){
        //döndürülecek dize. Girdi dizesi ile aynı uzunlukta.
        double[] probabilities = new double[logits.length];

        //e^(v-max)'ların değerlerinin toplamı. En son değerler, toplamları 1
        //olacak şekilde normalize edilirken kullanılacak.
        double sum = 0.0;

        //en büyük değeri bul
        double max = logits[0];
        for(double v : logits) if(v > max) max = v;

        for(int i = 0; i < logits.length; i++){
            probabilities[i] = Math.exp(logits[i] - max);//e^(x - max)

            //çıkan değeri sum'a ekle (normalizasyon için)
            sum += probabilities[i];
        }

        //bütün değerleri toplamları 1 olacak şekilde 0-1 arasına normalize eder
        for(int i = 0; i < logits.length; i++) probabilities[i] /= sum;

        return probabilities;
    }

    /**
     * Girilen input ile modelin bütün katmanlarını ileri besler.
     * @param input : {@link #INPUT_SIZE} genişliğindeki input katmanı
     * @return : ileri beslemeden sonraki ham skorlar
     */
    public double[] feedForward(double[] input){
        double[] currentSignal = input;

        //ileri besleme
        for(Layer layer : layers)
            //dizeyi her katmandan geçir
            currentSignal = layer.forwardPropagation(currentSignal);

        //en son normalizasyon için softmax fonksiyonuna sok
        return softmax(currentSignal);
    }

    /**
     * Kullanıcının modelin tahminini almak için asıl kullanacağı metot.
     * Kullanıcı {@link #INPUT_SIZE} genişliğinde düzleştirilmiş dizeyi verir,
     * yapay zekanın tahmin ettiği harf kodunu alır.
     *
     * @param onePixels : düzleştirilmiş resmin dizesi
     * @return : modelin tahmin ettiği harfin kodu
     */
    public int guess(double[] onePixels){
        //modelin tahmininin olasılık dağılımını al(ileri besle)
        double[] outputProbabilities = feedForward(onePixels);

        //modelin en yüksek değer verdiği çıktı
        int bestGuess = 0;
        //en yüksek olasılık değeri
        double maxProb = outputProbabilities[0];

        for(int i = 1; i < outputProbabilities.length; i++){
            //eğer mevcut olasılık en yüksek olasılıktan yüksekse
            if(outputProbabilities[i] > maxProb){
                //en yüksek olasılığı güncelle
                maxProb = outputProbabilities[i];
                //yeni en iyi tahmini güncelle
                bestGuess = i;
            }
        }

        //en iyi tahmini döndür
        return bestGuess;
    }

    /**
     * Modelin öğrenme (backpropagation + gradient descent) fonksiyonu. Eğitim veri setindeki tek
     * bir örneği modele gösterir, modelin tahmini ile olması gereken cevabı ({@code targetLabel})
     * karşılaştırır ve aradaki hatayı çıktı katmanından girdi katmanına doğru geriye yayarak
     * {@link Layer#weights} ve {@link Layer#bias} değerlerini bu hatayı azaltacak yönde günceller.
     * <br><br>
     * Adım adım:<br><br>
     * 1: {@link #feedForward} ile normal bir tahmin yapılır (ileri besleme); bu sırada her katman
     * geri yayılımda kullanılmak üzere kendi girdisini/çıktısını hafızaya alır
     * ({@link Layer#latestEntries}, {@link Layer#latestExits}).
     * <br><br>
     * 2: Hedef (doğru) sınıf için one-hot bir dize oluşturulur (sadece doğru sınıfın indexi 1, gerisi 0).
     * <br><br>
     * 3: Softmax + Cross-Entropy kaybının çıktı katmanına göre türevi hesaplanır. Bu ikisi birlikte
     * kullanıldığında türev sadeleşip şu basit forma iner:<br>
     * {@code gradient_i = tahminEdilenOlasılık_i - hedef_i}<br>
     * (bu yüzden kaybın kendisini ayrıca hesaplamaya gerek kalmıyor, direkt gradyanla başlanıyor)
     * <br><br>
     * 4: Katmanlar sondan başa doğru gezilir (backpropagation). Her katmanda zincir kuralı
     * (chain rule) ile:<br>
     * - {@code bias} güncellenir: {@code bias_i -= learningRate * gradient_i}<br>
     * - {@code weight} güncellenir: {@code weights[i][j] -= learningRate * gradient_i * latestEntries[j]}<br>
     * - bir önceki katmana taşınacak gradyan biriktirilir: {@code nextGradients[j] += gradient_i * weights[i][j]}
     * <br><br>
     * 5: Bir önceki katman {@link Layer#useRelu ReLU} kullanıyorsa, o katmanın "kapalı" olan
     * nöronlarının (çıktısı &lt;= 0) gradyanı sıfırlanır, çünkü ReLU'nun türevi negatif/sıfır
     * bölgede 0'dır. {@link Layer#latestExits} aslında post-activation (ReLU sonrası) değer
     * olmasına rağmen bunu kontrol etmek yeterlidir; çünkü ReLU zaten sıfırın altındaki her
     * pre-activation değerini 0'a eşitler, yani {@code latestExits <= 0 <=> pre-activation <= 0}.
     * <br><br>
     * 6: Bu şekilde hesaplanan gradyan bir sonraki turda (bir önceki katman için) kullanılmak üzere
     * {@code currentGradients}'e atanır ve en baştaki katmana kadar bu işlem tekrarlanır.
     *
     * @param input : eğitim verisindeki tek bir örneğin düzleştirilmiş pikselleri
     * @param targetLabel : bu örneğin olması gereken doğru sınıfı (label)
     * @param learningRate : ağırlıkların/sapmaların ne kadar büyük adımlarla güncelleneceği (öğrenme hızı)
     * @return : modelin bu örnek için (güncellemeden önceki) tahmini doğruysa 1, yanlışsa 0
     */
    public int learn(double[] input, int targetLabel, double learningRate){
        double[] outputProbabilities = feedForward(input); //ileri besleme yaparak modelin tahminini al

        //modelin en yüksek olasılık verdiği sınıfı bul (sadece doğruluk oranını ölçmek için, öğrenmeyi etkilemez)
        int bestGuess = 0;
        double maxProb = outputProbabilities[0];
        for(int i = 1; i < outputProbabilities.length; i++){
            if(outputProbabilities[i] > maxProb){
                maxProb = outputProbabilities[i];
                bestGuess = i;
            }
        }
        int isCorrect = (bestGuess == targetLabel) ? 1 : 0;

        //hedef sınıf için one-hot dize oluştur (doğru cevabın indexi 1, diğerleri 0)
        double[] targets = new double[OUTPUT_SIZE];
        targets[targetLabel] = 1.0;

        //softmax + cross-entropy kaybının çıktı katmanına göre türevi: tahmin - hedef
        double[] currentGradients = new double[OUTPUT_SIZE];
        for(int i = 0; i < OUTPUT_SIZE; i++)
            currentGradients[i] = outputProbabilities[i] - targets[i];

        //katmanları sondan başa doğru gez (backpropagation)
        for(int l = layers.length - 1; l >= 0; l--){
            Layer layer = layers[l];

            //bir önceki katmana taşınacak gradyanların biriktirileceği dize
            double[] nextGradients = new double[layer.numberOfEntries];

            for(int i = 0; i < layer.numberOfExits; i++){
                double grad = currentGradients[i];

                //sapma değerinin türevi 1 olduğu için doğrudan gradyan kadar güncellenir
                layer.bias[i] -= learningRate * grad;

                for(int j = 0; j < layer.numberOfEntries; j++){
                    //zincir kuralı: bu ağırlığın bir önceki katmandaki nörona olan payı kadar gradyanı ona da taşı
                    nextGradients[j] += grad * layer.weights[i][j];

                    //ağırlığı hatayı azaltacak yönde (gradyanın tersine) güncelle
                    layer.weights[i][j] -= learningRate * grad * layer.latestEntries[j];
                }
            }

            //bir önceki katman ReLU kullanıyorsa, o katmanda "kapalı" (çıktısı <= 0) olan nöronların
            //gradyanını sıfırla, çünkü ReLU'nun türevi negatif/sıfır bölgede 0'dır
            if(l > 0 && layers[l - 1].useRelu)
                for(int j = 0; j < nextGradients.length; j++)
                    if(layers[l - 1].latestExits[j] <= 0)
                        nextGradients[j] = 0;

            //bu katman için hesaplanan gradyan, bir önceki katmanın gradyanı olarak kullanılacak
            currentGradients = nextGradients;
        }

        return isCorrect;
    }
}

/**
 * Layer {@link PolatorMLP} modelinin her bir katmanı. İçinde katmanın
 * {@link #weights}'lerini, {@link #bias}'larını, ve geri besleme için {@link #latestEntries} ile {@link #latestExits}'i tutar
 */
class Layer{

    //katman boyutları
    /**Bir önceki katmandan gelen nöron sayısı*/
    public int numberOfEntries;
    /**Bu katmandaki nöron sayısı*/
    public int numberOfExits;
    /**son katmanda(çıktı) {@link PolatorMLP#softmax} fonksiyonunu kullanmadan önce {@link Layer#relu} kullanmayacağız, çünkü
     * ReLU tüm negatif logit'leri silerek bilginin kaybolmasına, yanlış olasılık dağılımlarına ve modelin doğru öğrenememesine yol açar*/
    public boolean useRelu;

    /**katmanın bütün nöronlarının kendinden önceki katmandaki her bir nöron ile kurduğu bağların ağırlık değerleri.<br>
     * {@code double[numberOfExits][numberOfEntries]} şeklinde tanımlanır
     */
    public double[][] weights; //nöronları ağırlıkları
    /**her bir nöronun ileri beslemede bağlantılarından oluştuduğu değere ekleyeceği sapma değeri (ön yargı).*/
    public double[] bias;

    //geri besleme için
    /**Aktivasyon fonksiyonundan önceki ham girdiler.*/
    public double[] latestEntries;
    /**Aktivasyon fonksiyonundan çıkmış net nöron değerleri.*/
    public double[] latestExits;

    /**
     *
     * @param numOfEntries : önceki katmanın nöron sayısı
     * @param numOfExits : bu katmandaki nöron sayısı
     * @param useRelu : katmanda ileri beslemede {@link #relu} fonksiyonunun kullanılıp kullanılmayayacağı. çıktı katmanında(en sonuncu) ReLU kullanılmaz
     */
    public Layer(int numOfEntries, int numOfExits, boolean useRelu){
        this.numberOfEntries = numOfEntries;
        this.numberOfExits = numOfExits;
        this.useRelu = useRelu;

        weights = new double[numOfExits][numOfEntries];
        bias = new double[numOfExits];

        //Ağırlıklara başlangıçta rastgele küçük sayılar ver(He / Xavier Başlatımı)
        java.util.Random r = new java.util.Random();
        double deviationLimit = Math.sqrt(2.0 / numOfEntries);//Sayıların patlamasını önleyen matematiksel oran

        for(int i = 0; i < numberOfExits; i++){
            bias[i] = 0.0;//Sapmaları sıfırla başlatmak standarttır
            for(int j = 0; j < numberOfEntries; j++)
                //-deviationLimit ile +deviationLimit arasında rastgele sayılar üretiyoruz
                weights[i][j] = (r.nextDouble() * 2 - 1) * deviationLimit;
        }
    }

    /**girilen değer sıfırdan büyükse değeri, küçükse sıfır dönüren fonksiyon*/
    private double relu(double x){ return Math.max(0, x); }

    /**
     * Katmanın ileri besleme (forward propagation) işlemini yapar: bir önceki katmandan gelen
     * her girdiyi kendi {@link #weights}'leriyle çarpıp toplar, üstüne {@link #bias}'ı ekler ve
     * (son katman değilse) sonucu {@link #relu} fonksiyonundan geçirir:<br>
     * {@code z_i = bias_i + Σ (entries_j * weights[i][j])}<br>
     * {@code output_i = useRelu ? relu(z_i) : z_i}
     * <br><br>
     * Girdiler ({@link #latestEntries}) ve çıktılar ({@link #latestExits}) burada hafızaya alınır
     * çünkü geri yayılım (backpropagation, bkz. {@link PolatorMLP#learn}) türevleri hesaplarken
     * bu katmanın ileri beslemede ürettiği değerlere ihtiyaç duyar.
     *
     * @param entries : önceki katmanın output'u
     * @return : nöronlar değerleri işledikten sonra oluşan output
     */
    public double[] forwardPropagation(double[] entries){
        this.latestEntries = entries;//Geriye yayılım için girdiyi hafızaya al
        double[] outputs = new double[numberOfExits];

        for(int i = 0; i < numberOfExits; i++){
            double total = bias[i];//çıktıya önce sapma değerini ekle

            //nöronun önceki katmanlardaki nöronlarla kurduğu her bağdaki weight değeri ile önceki katmandaki
            //bağ kurulan nöronların çıktı değerlerini çarpıp mevcut nöronun çıktı değerine ekle
            for(int j = 0; j < numberOfEntries; j++)
                total += entries[j] * weights[i][j];

            //eğer son katman değilse ReLU kullan
            if(useRelu) outputs[i] = relu(total);
            else outputs[i] = total;
        }

        this.latestExits = outputs; //sonucu geri yayılım için kaydet
        return outputs;
    }

    /**
     * Katman bütün ağırlıklarını ve sapma değerlerini verilen dosyaya kaydeder
     * @param dos : değerlerin kaydedileceği {@link DataOutputStream} dosyası
     */
    public void save(DataOutputStream dos) throws IOException {

        //önce ağırlıkları kaydet
        for(double[] weight : weights)
            for(double v : weight) dos.writeDouble(v);

        //sonra sapma değerlerini
        for(double bia : bias) dos.writeDouble(bia);

    }
    /**
     * Katman bütün değerleri {@link #save}'de kaydettiği düzen ile geri yükler
     * @param dis : değerlerin kaydedileceği {@link DataInputStream} dosyası
     */
    public void load(DataInputStream dis) throws IOException{

        for(int i = 0; i < weights.length; i++)
            for(int j = 0; j < weights[i].length; j++)
                weights[i][j] = dis.readDouble();

        for(int i = 0; i < bias.length; i++)
            bias[i] = dis.readDouble();

    }
}
