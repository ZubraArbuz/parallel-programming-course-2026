import java.util.Arrays;

public class SingleThreadCollector implements MetricsCollector{
    private final long[] buckets = new long[Snapshot.BUCKETS];
    private long count = 0;
    private long sum = 0;
    private long min = Long.MAX_VALUE;
    private long max = 0;

    @Override
    public void record(long value){
        buckets[Snapshot.bucketOf(value)]++;
        count++;
        sum+=value;
        if(value<min) min = value;
        if(value>max) max = value;
    }
    @Override
    public Snapshot snapshot(){
        long[] copy = Arrays.copyOf(buckets, buckets.length);
        return Snapshot.of(copy,count,sum,min,max);
    }
}
