/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package org.exoplatform.social.core.attachment.storage;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;
import java.util.Date;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.file.model.FileInfo;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileNotReadyException;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.services.thumbnail.ImageThumbnailService;
import org.exoplatform.social.attachment.model.ObjectAttachmentId;

import io.meeds.social.image.plugin.FileThumbnailPlugin;

/**
 * The file as stored is read from its stored stream, never through
 * {@link FileService#getFile(long)}, which loads it.
 */
@RunWith(MockitoJUnitRunner.class)
public class FileAttachmentStorageStreamTest {

  private static final long          FILE_ID       = 5L;

  private static final ObjectAttachmentId ATTACHMENT_ID = new ObjectAttachmentId("5", "contentBlock", "block");

  @Mock
  private FileService                fileService;

  @Mock
  private ImageThumbnailService      imageThumbnailService;

  private final InputStream          stored        = new ByteArrayInputStream(new byte[] { 1, 2, 3 });

  private FileAttachmentStorage      storage;

  @Before
  public void setUp() {
    storage = new FileAttachmentStorage(fileService, imageThumbnailService);
  }

  @Test
  public void aFileAskedWithNoSizeIsReadFromItsStoredStream() throws Exception {
    stored("video/mp4");

    assertSame(stored, storage.getAttachmentInputStream(ATTACHMENT_ID, null));
    assertSame(stored, storage.getAttachmentInputStream(ATTACHMENT_ID, ""));
    verify(fileService, never()).getFile(anyLong());
  }

  @Test
  public void aSizeAskedOfAFileThatIsNoImageIsReadFromItsStoredStream() throws Exception {
    stored("video/mp4");

    assertSame(stored, storage.getAttachmentInputStream(ATTACHMENT_ID, "100x100"));
    verify(fileService, never()).getFile(anyLong());
    verify(imageThumbnailService, never()).getOrCreateThumbnail(anyString(), anyString(), anyString(), anyInt(), anyInt());
  }

  @Test
  public void anImageAskedWithAZeroDimensionIsReadFromItsStoredStream() throws Exception {
    stored("image/png");

    assertSame(stored, storage.getAttachmentInputStream(ATTACHMENT_ID, "0x0"));
    assertSame(stored, storage.getAttachmentInputStream(ATTACHMENT_ID, "100x0"));
    verify(fileService, never()).getFile(anyLong());
    verify(imageThumbnailService, never()).getOrCreateThumbnail(anyString(), anyString(), anyString(), anyInt(), anyInt());
  }

  @Test
  public void anImageWithNoThumbnailOrAFailedOneIsReadFromItsStoredStream() throws Exception {
    stored("image/png");
    when(imageThumbnailService.getOrCreateThumbnail(FileThumbnailPlugin.FILE_TYPE, "5", "john", 100, 50)).thenReturn(null);
    when(imageThumbnailService.getOrCreateThumbnail(FileThumbnailPlugin.FILE_TYPE, "5", "john", 200, 50)).thenThrow(new IllegalStateException("resize failed"));

    assertSame(stored, storage.getAttachmentInputStream(ATTACHMENT_ID, "100x50"));
    assertSame(stored, storage.getAttachmentInputStream(ATTACHMENT_ID, "200x50"));
    verify(fileService, never()).getFile(anyLong());
  }

  @Test
  public void aResizedImageIsAnsweredFromItsThumbnail() throws Exception {
    when(fileService.getFileInfo(FILE_ID)).thenReturn(fileInfo("image/png"));
    FileItem thumbnailItem = new FileItem(fileInfo("image/png"), new ByteArrayInputStream(new byte[] { 9 }));
    when(imageThumbnailService.getOrCreateThumbnail(FileThumbnailPlugin.FILE_TYPE, "5", "john", 100, 50)).thenReturn(thumbnailItem);

    try (InputStream thumbnail = storage.getAttachmentInputStream(ATTACHMENT_ID, "100x50")) {
      assertArrayEquals(new byte[] { 9 }, thumbnail.readAllBytes());
    }
    verify(fileService, never()).getFileInputStream(anyLong());
    verify(fileService, never()).getFile(anyLong());
  }

  @Test
  public void aFileWithNoInformationIsAMissingFile() {
    when(fileService.getFileInfo(FILE_ID)).thenReturn(null);

    assertThrows(NoSuchFileException.class, () -> storage.getAttachmentInputStream(ATTACHMENT_ID, null));
  }

  @Test
  public void aFileWithNoStoredContentIsAMissingFile() throws Exception {
    when(fileService.getFileInfo(FILE_ID)).thenReturn(fileInfo("video/mp4"));
    when(fileService.getFileInputStream(FILE_ID)).thenReturn(null);

    assertThrows(NoSuchFileException.class, () -> storage.getAttachmentInputStream(ATTACHMENT_ID, null));
  }

  @Test
  public void aFileNotReadyReachesTheCallerAsIs() throws Exception {
    when(fileService.getFileInfo(FILE_ID)).thenReturn(fileInfo("video/mp4"));
    when(fileService.getFileInputStream(FILE_ID)).thenThrow(new FileNotReadyException("copying"));

    assertThrows(FileNotReadyException.class, () -> storage.getAttachmentInputStream(ATTACHMENT_ID, null));
  }

  @Test
  public void theFileAsStoredIsAskedUnlessAnImageIsResized() {
    assertTrue(FileAttachmentStorage.isOriginalAsked("video/mp4", "100x100"));
    assertTrue(FileAttachmentStorage.isOriginalAsked(null, "100x100"));
    assertTrue(FileAttachmentStorage.isOriginalAsked("image/png", null));
    assertTrue(FileAttachmentStorage.isOriginalAsked("image/png", "0x0"));
    assertTrue(FileAttachmentStorage.isOriginalAsked("image/png", "0x100"));
    assertFalse(FileAttachmentStorage.isOriginalAsked("image/png", "100x100"));
  }

  private void stored(String mimeType) throws Exception {
    when(fileService.getFileInfo(FILE_ID)).thenReturn(fileInfo(mimeType));
    when(fileService.getFileInputStream(FILE_ID)).thenReturn(stored);
  }

  private static FileInfo fileInfo(String mimeType) {
    return new FileInfo(FILE_ID, "file", mimeType, "attachment", 3, new Date(), "john", "sum", false);
  }

}
