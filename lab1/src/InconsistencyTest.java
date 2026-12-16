import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

public class InconsistencyTest {
    public static void run(MetricsCollector collector, long[] values) throws InterruptedException {
        int T = 4;
        int snapshots = 10000;

        CountDownLatch start = new CountDownLatch(1);
        AtomicBoolean stop = new AtomicBoolean(false);

        long[] ops = new long[T];
        Thread[] workers = new Thread[T];

        for(int k = 0; k < T; k++){
            int finalK = k;

            workers[k] = new Thread(() -> {
                long localCount = 0;
                int i = finalK * 1000;

                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                while(!stop.get()){
                    collector.record(values[i]);
                    localCount++;
                    i++;
                    if(i == values.length) i = 0;
                }
                ops[finalK] = localCount;
            });

            workers[k].start();
        }
        int less = 0;
        int greater = 0;

        start.countDown();

        try{
            for(int i = 0; i < snapshots; i++){
                Snapshot s = collector.snapshot();
                long bucketSum = Arrays.stream(s.buckets()).sum();
                if(bucketSum < s.count()){
                    less++;
                } else if (bucketSum > s.count()) {
                    greater++;
                }
            }
        } finally {
            stop.set(true);

            for(Thread worker : workers){
                worker.join();
            }
        }

        long actualCount = Arrays.stream(ops).sum();
        Snapshot result = collector.snapshot();

        int inconsistent = less + greater;

        System.out.printf("Битые снимки: %d / %d%n", inconsistent, snapshots);

        System.out.println("Сумма корзин < count: " + less);
        System.out.println("Сумма корзин > count: " + greater);

        System.out.println("Реальное число записей: " + actualCount);
        System.out.println("Итоговый count: " + result.count());

        System.out.println("Разница: " + (result.count() - actualCount));
    }

    public static void main(String[] args) throws InterruptedException {
        long[] values = Main.generate();

        run(new DoubleBufferCollector(), values);
    }
}
