package multithreading.filemanager.lock;

import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

public class PathLockManager {

    private final ConcurrentHashMap<Path, ReentrantReadWriteLock> lockRegistry=new ConcurrentHashMap<>();

    private ReentrantReadWriteLock getLock(Path path){
        Objects.requireNonNull(path, "Path must not be null");
        Path normalizedPath=path.toAbsolutePath().normalize();
        ReentrantReadWriteLock lock=lockRegistry.get(normalizedPath);
        if(lock==null){
            lock=lockRegistry.computeIfAbsent(normalizedPath,p-> new ReentrantReadWriteLock(true));
        }
        return lock;
    }

    public <T> T executeWithReadLock(Path path, Supplier<T> action){
        Objects.requireNonNull(action, "Action must not be null");
        ReentrantReadWriteLock rwLock= getLock(path);
        rwLock.readLock().lock();
        try{
            return action.get();
        }finally {
            rwLock.readLock().unlock();
        }
    }

    public <T> T executeWithWriteLock(Path path,Supplier<T> action){
        Objects.requireNonNull(action, "Action must not be null");
        ReentrantReadWriteLock rwLock=getLock(path);
        rwLock.writeLock().lock();
        try {
            return action.get();
        }finally {
            rwLock.writeLock().unlock();
        }
    }

    public void executeWithWriteLock(Path path, Runnable action){
        Objects.requireNonNull(action, "Action must not be null");
        executeWithWriteLock(path,()->{
            action.run();
            return null;
        });
    }
}
