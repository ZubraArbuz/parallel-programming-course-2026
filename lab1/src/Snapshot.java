public record Snapshot (long[] buckets,
                        long count,
                        long sum,
                        long min,
                        long max,
                        long p50,
                        long p99) {
    public static final int BUCKETS = 256;

    public static int bucketOf(long value) {
        return (int) Math.min(value/4, BUCKETS - 1);
    }

    public static long percentile(long[] buckets, long count, double q){
        double threshold = count * q;
        long acc = 0;
        for(int i =0; i < BUCKETS; i++){
            acc +=buckets[i];
            if (acc >= threshold) return i * 4L;
        }
        return (BUCKETS - 1) * 4L;
    }
    public static Snapshot of(long[] bucketsCopy, long count, long sum, long min, long max){
        return new Snapshot(bucketsCopy,
                count,
                sum,
                min,
                max,
                percentile(bucketsCopy,count,0.5),
                percentile(bucketsCopy,count,0.99));
    }
}
