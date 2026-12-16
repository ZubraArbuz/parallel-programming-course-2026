import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

public class Main {
    public static final int SIZE = 1048576;
    public static long[] generate() {
        double[] cdf = new double[1023 +1];
        for(int k = 1; k <= 1023; k++){
            cdf[k] = cdf[k-1] + 1.0 / Math.pow(k,1.15);
        }
        Random rng = new Random(42);
        long[] values = new long[SIZE];
        for(int i = 0; i< SIZE; i++){
            double x = rng.nextDouble() * cdf[1023];
            int low = 1;
            int high = 1023;
            while (low < high){
                int mid = (low + high) / 2;
                if(cdf[mid] > x) high = mid;
                else low = mid +1;
            }
            values[i] = low;
        }
        return values;
    }

    public static double run(MetricsCollector collector, long[] values, int T, double seconds) throws InterruptedException{
        CountDownLatch start = new CountDownLatch(1);
        AtomicBoolean stop = new AtomicBoolean(false);
        long[] ops = new long[T];
        Thread[] w = new Thread[T];
        for (int k = 0; k < T; k++){
            int finalK = k;
            w[k] = new Thread(() -> {
                long local_count = 0;
                int i = finalK * 1000;
                try{
                    start.await();
                } catch(InterruptedException e){
                    return;
                }
                while (!stop.get()) {
                    collector.record(values[i]);
                    local_count++;
                    i++;
                    if(i == values.length) i = 0;
                }
                ops[finalK] = local_count;
            });
            w[k].start();
        }
        long t0 = System.nanoTime();
        start.countDown();
        Thread.sleep((long) (seconds * 1000));
        stop.set(true);
        long t1 = System.nanoTime();
        for (int i = 0; i < w.length; i++){
            w[i].join();
        }
        long total = 0;
        for(int i = 0; i < ops.length; i++){
            total += ops[i];
        }
        return total/((t1-t0) / 1e9);
    }
    public static double measurePoint(MetricsCollector collector, long[] values, int T) throws InterruptedException{
        run(collector,values,T,5);
        double[] results = new double[5];
        for(int i = 0; i < 5; i++){
            results[i] = run(collector,values,T,5);
        }
        System.out.println(collector.snapshot().count());
        Arrays.sort(results);
        return results[2];
    }



    public static void main(String[] args) throws InterruptedException{
        // Этап 0. Однопоточная база и замерялка
//        long[] values = generate();
//        int[] threadCounts = {1};
//        for (int T : threadCounts) {
//            MetricsCollector collector = new SingleThreadCollector();
//            double opsPerSec = measurePoint(collector, values, T);
//            System.out.printf("T=%d: %.1f млн оп в с%n", T, opsPerSec / 1e6);
//        }

        long[] values = generate();
        int[] logicalThreadCount = {1,2,4,8,12};
        for(int T: logicalThreadCount){
            MetricsCollector collector = new DoubleBufferCollector();
            double opsPerSec = measurePoint(collector,values,T);
            System.out.printf("T=%d: %.1f млн оп в с%n",T,opsPerSec/1e6);
        }
    }
}
