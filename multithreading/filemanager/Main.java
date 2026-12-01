package multithreading.filemanager;

import multithreading.filemanager.config.FileManagerConfig;
import multithreading.filemanager.core.FileManager;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.CompletableFuture;

public class Main {
    public static void main(String[] args) {
        try (FileManagerConfig config=new FileManagerConfig()){
            FileManager fileManager= config.fileManager();

            Path folder= Paths.get("demo-data");
            Path file=folder.resolve("sample.txt");

            fileManager.createFolder(folder)
                    .thenCompose(created -> fileManager.createFile(file))
                    .join();

            fileManager.writeFile(file, "Hello from SOLID Pure Java!").join();

            CompletableFuture<String> readTask1 = fileManager.readFile(file);
            CompletableFuture<String> readTask2 = fileManager.readFile(file);

            CompletableFuture.allOf(readTask1, readTask2).join();

            System.out.println("Result 1: " + readTask1.join());
            System.out.println("Result 2: " + readTask2.join());
        }
    }
}
