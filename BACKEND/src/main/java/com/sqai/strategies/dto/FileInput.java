package com.sqai.strategies.dto;

public class FileInput {
    private final String fileName;
    private final byte[] content;

    public FileInput(String fileName, byte[] content) {
        this.fileName = fileName;
        this.content = content;
    }

    public String getFileName() { return fileName; }
    public byte[] getContent() { return content; }

    public String getExtension() {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(dot + 1).toLowerCase() : "txt";
    }
}
