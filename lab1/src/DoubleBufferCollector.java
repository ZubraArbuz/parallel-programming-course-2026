import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

public class DoubleBufferCollector implements MetricsCollector {

    private final long[] globalBuckets =
            new long[Snapshot.BUCKETS];

    private long globalCount = 0;
    private long globalSum = 0;
    private long globalMin = Long.MAX_VALUE;
    private long globalMax = 0;

    private static final int NOWHERE = -1;

    private static final class ThreadBuffers {

        final long[][] buckets = new long[2][Snapshot.BUCKETS];

        final long[] count = new long[2];
        final long[] sum = new long[2];

        final long[] min = {
                Long.MAX_VALUE,
                Long.MAX_VALUE
        };

        final long[] max = new long[2];

        final AtomicInteger inside = new AtomicInteger(NOWHERE);
    }

    private volatile int active = 0;

    private final Object snapLock = new Object();

    private final List<ThreadBuffers> allStates = new ArrayList<>();

    private final ThreadLocal<ThreadBuffers> myState =
            ThreadLocal.withInitial(() -> {

                ThreadBuffers state = new ThreadBuffers();

                synchronized (snapLock) {
                    allStates.add(state);
                }

                return state;
            });

    @Override
    public void record(long value) {
        ThreadBuffers s = myState.get();


        int b = active;
        s.inside.set(b);
//        int b;
//
//        while (true) {
//            b = active;
//            s.inside.set(b);
//
//            if (active == b) {
//                break;
//            }
//
//            s.inside.setRelease(NOWHERE);
//        }

        int bucket = Snapshot.bucketOf(value);

        s.buckets[b][bucket]++;
        s.count[b]++;
        s.sum[b] += value;

        s.min[b] = Math.min(s.min[b], value);
        s.max[b] = Math.max(s.max[b], value);

        s.inside.setRelease(NOWHERE);
    }

    @Override
    public Snapshot snapshot() {
        synchronized (snapLock) {

            int old = active;
            active = 1 - old;

            for (ThreadBuffers s : allStates) {

                while (s.inside.get() == old) {
                    Thread.onSpinWait();
                }

                for (int i = 0; i < Snapshot.BUCKETS; i++) {
                    globalBuckets[i] += s.buckets[old][i];
                }

                globalCount += s.count[old];
                globalSum += s.sum[old];

                globalMin = Math.min(globalMin, s.min[old]);
                globalMax = Math.max(globalMax, s.max[old]);

                Arrays.fill(s.buckets[old], 0);

                s.count[old] = 0;
                s.sum[old] = 0;
                s.min[old] = Long.MAX_VALUE;
                s.max[old] = 0;
            }

            return Snapshot.of(
                    globalBuckets.clone(),
                    globalCount,
                    globalSum,
                    globalMin,
                    globalMax
            );
        }
    }
}