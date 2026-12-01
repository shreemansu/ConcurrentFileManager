package multithreading.filemanager.core;

import multithreading.filemanager.lock.PathLockManager;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

public class ConcurrentFileManagerImpl implements FileManager{

    private final PathLockManager lockManager;
    private final ExecutorService executor;

    public ConcurrentFileManagerImpl(PathLockManager lockManager, ExecutorService executor) {
        this.lockManager = Objects.requireNonNull(lockManager, "LockManager must not be null");
        this.executor = Objects.requireNonNull(executor, "Executor must not be null");
    }


    @Override
    public CompletableFuture<Boolean> createFolder(Path dirPath) {
        Objects.requireNonNull(dirPath, "Directory path must not be null");
        Supplier<Boolean> task=()-> lockManager.executeWithWriteLock(dirPath,()->{
            try {
                if (Files.isDirectory(dirPath)){
                    return false;
                }
                Files.createDirectories(dirPath);
                return true;
            }catch (IOException e){
                throw new UncheckedIOException("Failed to create directory: "+dirPath,e);
            }
        });
        return CompletableFuture.supplyAsync(task,executor);
    }

    @Override
    public CompletableFuture<Boolean> createFile(Path filePath) {
        Objects.requireNonNull(filePath, "File path must not be null");
        Supplier<Boolean> task=()-> lockManager.executeWithWriteLock(filePath,()->{
            try {
                if (Files.isRegularFile(filePath)){
                    return false;
                }
                Files.createFile(filePath);
                return true;
            }catch (IOException e){
                throw new UncheckedIOException("Failed to create file: "+filePath,e);
            }
        });
        return CompletableFuture.supplyAsync(task,executor);
    }

    @Override
    public CompletableFuture<Void> writeFile(Path filePath, String content) {
        Objects.requireNonNull(filePath, "File path must not be null");
        Objects.requireNonNull(content, "Content must not be null");
        Runnable task=()-> lockManager.executeWithWriteLock(filePath,()->{
            try {
                Files.writeString(filePath,content, StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
            }catch (IOException e){
                throw new UncheckedIOException("Failed to write to file: "+filePath,e);
            }
        });
        return CompletableFuture.runAsync(task,executor);
    }

    @Override
    public CompletableFuture<String> readFile(Path filePath) {
        Objects.requireNonNull(filePath, "File path must not be null");
        Supplier<String> task=()-> lockManager.executeWithReadLock(filePath,()->{
            try {
                return Files.readString(filePath);
            }catch (IOException e){
                throw new UncheckedIOException("Failed to read file: "+filePath,e);
            }
        });
        return CompletableFuture.supplyAsync(task,executor);
    }
}
