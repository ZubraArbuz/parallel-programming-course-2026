public class EmptyLockCollector implements MetricsCollector{
    SingleThreadCollector collector = new SingleThreadCollector();
    @Override
    public synchronized void record(long value) {

    }
    @Override
    public synchronized Snapshot snapshot(){
        return Snapshot.of(new long[Snapshot.BUCKETS],0,0,Long.MAX_VALUE,0);
    }
}
