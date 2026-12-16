import java.util.concurrent.atomic.AtomicLong;

public class StripedLockCollector implements MetricsCollector {
    private static final int STRIPES = 16;
    private final Object[] locks = new Object[STRIPES];
    private final long[] buckets = new long[Snapshot.BUCKETS];
    private final AtomicLong count = new AtomicLong(0);
    private final AtomicLong sum = new AtomicLong(0);
    private final AtomicLong min = new AtomicLong(Long.MAX_VALUE);
    private final AtomicLong max = new AtomicLong(0);

    public StripedLockCollector(){
        for(int i = 0; i < STRIPES; i++){
            locks[i] = new Object();
        }
    }
    @Override
    public void record(long value){
        int b = Snapshot.bucketOf(value);
        synchronized (locks[b%STRIPES]){
            buckets[b]++;
        }
        count.incrementAndGet();
        sum.addAndGet(value);

        long curr=min.get();
        while(value < curr){
            if(min.compareAndSet(curr, value)) break;
            curr =min.get();
        }

        curr = max.get();
        while(value > curr){
            if(max.compareAndSet(curr, value)) break;
            curr = max.get();
        }
    }
    @Override
    public Snapshot snapshot(){
        long[] copy = new long[Snapshot.BUCKETS];
        for(int i = 0; i < STRIPES; i++){
            synchronized (locks[i]){
                for(int b = i; b < Snapshot.BUCKETS; b+=STRIPES){
                    copy[b] = buckets[b];
                }
            }
        }
        return Snapshot.of(copy,count.get(), sum.get(), min.get(),max.get());
    }

}
