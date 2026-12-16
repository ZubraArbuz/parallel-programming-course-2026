import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;

public class ThreadLocalCollector implements MetricsCollector {
    private static final class ThreadState{
        final AtomicLongArray buckets = new AtomicLongArray(256);
        final AtomicLong count = new AtomicLong();
        final AtomicLong sum = new AtomicLong();
        final AtomicLong min = new AtomicLong(Long.MAX_VALUE);
        final AtomicLong max = new AtomicLong(0);
    }

    private final List<ThreadState> allStates = new ArrayList<>();
    private final Object listLock = new Object();
    private final ThreadLocal<ThreadState> myState = ThreadLocal.withInitial(() -> {
        ThreadState state = new ThreadState();
        synchronized (listLock){
            allStates.add(state);
        }
        return state;
    });

    @Override
    public void record(long value){
        ThreadState s = myState.get();
        int b = (int) Math.min(value / 4, 255);
        s.buckets.setRelease(b, s.buckets.getPlain(b) + 1);
        s.count.setRelease(s.count.getPlain() + 1);
        s.sum.setRelease(s.sum.getPlain() + value);
        if (value < s.min.getPlain()) s.min.setRelease(value);
        if (value > s.max.getPlain()) s.max.setRelease(value);
    }

    @Override
    public Snapshot snapshot(){
        List<ThreadState> states;

        synchronized (listLock) {
            states = new ArrayList<>(allStates);
        }

        long[] buckets = new long[Snapshot.BUCKETS];

        long count = 0;
        long sum = 0;
        long min = Long.MAX_VALUE;
        long max = 0;

        for (ThreadState s : states) {
            for (int i = 0; i < Snapshot.BUCKETS; i++) {
                buckets[i] += s.buckets.get(i);
            }

            count += s.count.get();
            sum += s.sum.get();

            min = Math.min(min, s.min.get());
            max = Math.max(max, s.max.get());
        }

        return Snapshot.of(buckets, count, sum, min, max);
    }
}
