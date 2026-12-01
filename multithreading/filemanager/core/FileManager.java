package multithreading.filemanager.core;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public interface FileManager {
    CompletableFuture<Boolean> createFolder(Path dirPath);
    CompletableFuture<Boolean> createFile(Path filePath);
    CompletableFuture<Void> writeFile(Path filePath,String content);
    CompletableFuture<String> readFile(Path filePath);

}
