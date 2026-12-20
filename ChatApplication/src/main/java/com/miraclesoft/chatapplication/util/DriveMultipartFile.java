package com.miraclesoft.chatapplication.util;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

import org.springframework.web.multipart.MultipartFile;

public class DriveMultipartFile implements MultipartFile {

	private final String filename;
	private final String contentType;
	private final byte[] content;

	public DriveMultipartFile(String filename, String contentType, byte[] content) {

		this.filename = filename;
		this.contentType = contentType;
		this.content = content;
	}

	@Override
	public String getName() {
		return "files";
	}

	@Override
	public String getOriginalFilename() {
		return filename;
	}

	@Override
	public String getContentType() {
		return contentType;
	}

	@Override
	public boolean isEmpty() {
		return content == null || content.length == 0;
	}

	@Override
	public long getSize() {
		return content == null ? 0 : content.length;
	}

	@Override
	public byte[] getBytes() {
		return content;
	}

	@Override
	public InputStream getInputStream() {
		return new java.io.ByteArrayInputStream(content);
	}

	@Override
	public void transferTo(File destination) throws IOException {
		Files.write(destination.toPath(), content);
	}
}
