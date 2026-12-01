package multithreading.filemanager.config;

import multithreading.filemanager.core.ConcurrentFileManagerImpl;
import multithreading.filemanager.core.FileManager;
import multithreading.filemanager.lock.PathLockManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FileManagerConfig implements AutoCloseable{

    private final FileManager fileManager;
    private final PathLockManager pathLockManager;
    private final ExecutorService virtualThreadExecutor;

    public FileManagerConfig() {
        this.virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();
        this.pathLockManager = new PathLockManager();
        this.fileManager = new ConcurrentFileManagerImpl(this.pathLockManager,this.virtualThreadExecutor);
    }

    public FileManager fileManager(){
        return this.fileManager;
    }
    public PathLockManager pathLockManager(){
        return this.pathLockManager;
    }
    public ExecutorService executorService(){
        return this.virtualThreadExecutor;
    }


    @Override
    public void close() {
        if(virtualThreadExecutor!=null && !virtualThreadExecutor.isShutdown()){
            virtualThreadExecutor.close();
        }
    }
}
