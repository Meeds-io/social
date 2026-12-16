/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2020 - 2025 Meeds Association contact@meeds.io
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
package org.exoplatform.social.core.thumbnail;

import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.mockito.ArgumentCaptor;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.file.model.FileInfo;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.services.thumbnail.ImageResizeService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.test.AbstractCoreTest;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataType;
import org.exoplatform.social.metadata.thumbnail.model.ThumbnailObject;

import io.meeds.portal.thumbnail.model.FileContent;
import io.meeds.portal.thumbnail.plugin.ImageThumbnailPlugin;
import io.meeds.social.image.plugin.FileThumbnailPlugin;
import io.meeds.social.image.plugin.StoredSourceThumbnailPlugin;

public class ImageThumbnailServiceImplTest extends AbstractCoreTest {

  private static final String       STORED_SOURCE_TYPE = "storedSourceTest";

  private static final String       DERIVED_TYPE       = "derivedTest";

  private MetadataService           metadataService;

  private FileService               fileService;

  private ImageResizeService        imageResizeService;

  private ImageThumbnailServiceImpl imageThumbnailService;

  private Identity                  userIdentity;

  private StoredSourcePlugin        storedSourcePlugin;

  private DerivedPlugin             derivedPlugin;

  @Override
  public void setUp() throws Exception {
    super.setUp();
    metadataService = spy(getContainer().getComponentInstanceOfType(MetadataService.class));
    fileService = spy(getContainer().getComponentInstanceOfType(FileService.class));
    identityManager = getContainer().getComponentInstanceOfType(IdentityManager.class);
    imageResizeService = spy(getContainer().getComponentInstanceOfType(ImageResizeService.class));
    imageThumbnailService = new ImageThumbnailServiceImpl(metadataService,
                                                          fileService,
                                                          imageResizeService);
    userIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
    storedSourcePlugin = new StoredSourcePlugin();
    derivedPlugin = new DerivedPlugin();
    imageThumbnailService.addPlugin(storedSourcePlugin);
    imageThumbnailService.addPlugin(derivedPlugin);
  }

  @Override
  public void tearDown() throws Exception {
    // The plugins are held in a static map, shared with the container's service
    imageThumbnailService.removePlugin(STORED_SOURCE_TYPE);
    imageThumbnailService.removePlugin(DERIVED_TYPE);
    super.tearDown();
  }

  public void testGetOrCreateThumbnail() throws Exception {
    MetadataType metadataType = new MetadataType(5, "thumbnail");
    File file = new File(getClass().getClassLoader().getResource("test.png").getFile());
    byte[] content = Files.readAllBytes(file.toPath());
    FileItem fileThumbnail = new FileItem(null,
                                          "testAvatar",
                                          "image/png",
                                          "social",
                                          content.length,
                                          new Date(),
                                          userIdentity.getRemoteId(),
                                          false,
                                          new ByteArrayInputStream(content));
    fileThumbnail = fileService.writeFile(fileThumbnail);
    FileInfo fileInfo = fileThumbnail.getFileInfo();
    ThumbnailObject thumbnailObject = new ThumbnailObject("file", Long.toString(fileInfo.getId()));
    List<MetadataItem> metadataItemList = metadataService.getMetadataItemsByMetadataTypeAndObject(metadataType.getName(),
                                                                                                  thumbnailObject);
    assertEquals(0, metadataItemList.size());
    FileItem thumbnail = imageThumbnailService.getOrCreateThumbnail(fileThumbnail, 45, 45);
    assertNotNull(thumbnail);

    metadataItemList = metadataService.getMetadataItemsByMetadataTypeAndObject(metadataType.getName(),
            thumbnailObject);
    assertEquals(1, metadataItemList.size());

    thumbnail = imageThumbnailService.getOrCreateThumbnail(fileThumbnail, 45, 45);
    assertNotNull(thumbnail);
    metadataItemList = metadataService.getMetadataItemsByMetadataTypeAndObject(metadataType.getName(),
            thumbnailObject);
    assertEquals(1, metadataItemList.size());
  }

  public void testGetOrCreateThumbnailByFiletype() throws Exception {
    MetadataType metadataType = new MetadataType(5, "thumbnail");
    File file = new File(getClass().getClassLoader().getResource("test.png").getFile());
    byte[] content = Files.readAllBytes(file.toPath());
    FileItem fileThumbnail = new FileItem(null,
            "testAvatar",
            "image/png",
            "social",
            content.length,
            new Date(),
            userIdentity.getRemoteId(),
            false,
            new ByteArrayInputStream(content));
    fileThumbnail = fileService.writeFile(fileThumbnail);
    FileInfo fileInfo = fileThumbnail.getFileInfo();
    ThumbnailObject thumbnailObject = new ThumbnailObject("file", Long.toString(fileInfo.getId()));
    List<MetadataItem> metadataItemList = metadataService.getMetadataItemsByMetadataTypeAndObject(metadataType.getName(),
            thumbnailObject);
    assertEquals(0, metadataItemList.size());
    FileItem thumbnail = imageThumbnailService.getOrCreateThumbnail("file", String.valueOf(fileInfo.getId()), fileInfo.getUpdater(), 45, 45);

    assertNotNull(thumbnail);

    metadataItemList = metadataService.getMetadataItemsByMetadataTypeAndObject(metadataType.getName(),
            thumbnailObject);
    assertEquals(1, metadataItemList.size());

    thumbnail = imageThumbnailService.getOrCreateThumbnail("file", String.valueOf(fileInfo.getId()), fileInfo.getUpdater(), 45, 45);
    assertNotNull(thumbnail);
    metadataItemList = metadataService.getMetadataItemsByMetadataTypeAndObject(metadataType.getName(),
            thumbnailObject);
    assertEquals(1, metadataItemList.size());
  }
  /**
   * app-center's 192x192 icon read from a 128x128 PNG: the PNG itself is
   * answered, with its own stored id, no thumbnail file is stored, and a
   * flagged item records the outcome with the PNG's id as parent, so that the
   * next read decodes nothing.
   */
  public void testFileItemSourceSmallerThanSizeIsAnsweredItselfAndNotStored() throws Exception {
    FileItem png = writeFile("icon.png", "image/png", png(128, 128));
    String pngId = Long.toString(png.getFileInfo().getId());

    FileItem answer = imageThumbnailService.getOrCreateThumbnail(png, 192, 192);

    assertSame(png, answer);
    verify(fileService, never()).writeFile(any());
    MetadataItem item = getSingleItem(pngId, 192, 192);
    assertEquals("true", item.getProperties().get(ImageThumbnailServiceImpl.THUMBNAIL_UNSCALED_PROPERTY));
    assertEquals(pngId, item.getParentObjectId());

    answer = imageThumbnailService.getOrCreateThumbnail(png, 192, 192);

    assertEquals(png.getFileInfo().getId(), answer.getFileInfo().getId());
    assertTrue(Arrays.equals(png.getAsByte(), answer.getAsByte()));
    verify(imageResizeService, times(1)).scaleImage(any(), anyInt(), anyInt(), anyBoolean(), anyBoolean());
    verify(fileService, never()).writeFile(any());
    assertEquals(1, getItems(pngId, 192, 192).size());
  }

  /**
   * A 0x0 read and a read larger than the image, through a plugin declaring
   * its source is the stored file: the source's bytes are answered, unstored,
   * with its date; no file is stored; a flagged item with no parent keeps the
   * source's date; the same read again calls no resize.
   */
  public void testStoredSourceUnscaledIsAnsweredUnstoredAndNotDecodedAgain() throws Exception {
    byte[] image = png(100, 80);
    Date sourceDate = new Date(System.currentTimeMillis() - 60000);
    storedSourcePlugin.set(image, "image/png", sourceDate);
    String documentId = UUID.randomUUID().toString();
    String thumbnailId = STORED_SOURCE_TYPE + documentId;

    for (int[] size : new int[][] { { 0, 0 }, { 500, 400 } }) {
      FileItem answer = imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", size[0], size[1]);

      assertUnstoredSource(answer, image, sourceDate);
      // The source is read once: the array resized is the one answered
      ArgumentCaptor<byte[]> resized = ArgumentCaptor.forClass(byte[].class);
      verify(imageResizeService).scaleImage(resized.capture(), eq(size[0]), eq(size[1]), anyBoolean(), anyBoolean());
      assertSame(answer.getAsByte(), resized.getValue());
      MetadataItem item = getSingleItem(thumbnailId, size[0], size[1]);
      assertEquals("true", item.getProperties().get(ImageThumbnailServiceImpl.THUMBNAIL_UNSCALED_PROPERTY));
      assertEquals(String.valueOf(sourceDate.getTime()),
                   item.getProperties().get(ImageThumbnailServiceImpl.THUMBNAIL_SOURCE_DATE_PROPERTY));
      assertNull(item.getParentObjectId());
      assertNull(imageThumbnailService.getThumbnail(thumbnailId, size[0], size[1]));

      answer = imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", size[0], size[1]);

      assertUnstoredSource(answer, image, sourceDate);
      verify(imageResizeService, times(1)).scaleImage(any(), eq(size[0]), eq(size[1]), anyBoolean(), anyBoolean());
      assertEquals(1, getItems(thumbnailId, size[0], size[1]).size());
    }
    verify(fileService, never()).writeFile(any());
  }

  /**
   * An office document's 250x250 thumbnail from a conversion smaller than
   * that: a derived source, stored as today, and its second view answers the
   * stored copy with no new conversion.
   */
  public void testDerivedSourceUnscaledIsStoredAndAnsweredFromTheStoredCopy() throws Exception {
    derivedPlugin.set(png(200, 150), "image/jpeg");
    String documentId = UUID.randomUUID().toString();

    FileItem answer = imageThumbnailService.getOrCreateThumbnail(DERIVED_TYPE, documentId, "john", 250, 250);

    assertNotNull(answer);
    assertNotNull(answer.getFileInfo().getId());
    verify(fileService, times(1)).writeFile(any());
    MetadataItem item = getSingleItem(DERIVED_TYPE + documentId, 250, 250);
    assertNull(item.getProperties().get(ImageThumbnailServiceImpl.THUMBNAIL_UNSCALED_PROPERTY));
    assertEquals(answer.getFileInfo().getId().toString(), item.getParentObjectId());

    FileItem secondAnswer = imageThumbnailService.getOrCreateThumbnail(DERIVED_TYPE, documentId, "john", 250, 250);

    assertEquals(answer.getFileInfo().getId(), secondAnswer.getFileInfo().getId());
    assertEquals(1, derivedPlugin.reads);
    verify(fileService, times(1)).writeFile(any());
  }

  /**
   * The video frame posted through the public createThumbnail is not the
   * stored file: it is stored as today, even when the resize returns it
   * unscaled.
   */
  public void testPublicCreateThumbnailStoresAnUnscaledSource() throws Exception {
    byte[] frame = png(200, 150);
    String id = "videoThumbnail" + UUID.randomUUID();

    FileItem answer = imageThumbnailService.createThumbnail(id,
                                                            new FileContent(id, "frame.png", "image/png", new ByteArrayInputStream(frame)),
                                                            "john",
                                                            250,
                                                            250);

    assertNotNull(answer.getFileInfo().getId());
    verify(fileService, times(1)).writeFile(any());
    MetadataItem item = getSingleItem(id, 250, 250);
    assertNull(item.getProperties().get(ImageThumbnailServiceImpl.THUMBNAIL_UNSCALED_PROPERTY));
    assertEquals(answer.getFileInfo().getId(), imageThumbnailService.getThumbnail(id, 250, 250).getFileInfo().getId());
  }

  /**
   * A second read of an SVG image's thumbnail: the resize, which cannot decode
   * it and logs a WARN, is not called again, and no file is stored.
   */
  public void testUndecodableStoredSourceIsNotDecodedAgain() throws Exception {
    byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"10\" height=\"10\"><rect width=\"10\" height=\"10\"/></svg>".getBytes(StandardCharsets.UTF_8);
    storedSourcePlugin.set(svg, "image/svg+xml", new Date());
    String documentId = UUID.randomUUID().toString();

    imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 250, 250);
    FileItem answer = imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 250, 250);

    assertTrue(Arrays.equals(svg, answer.getAsByte()));
    verify(imageResizeService, times(1)).scaleImage(any(), anyInt(), anyInt(), anyBoolean(), anyBoolean());
    verify(fileService, never()).writeFile(any());
  }

  /**
   * An image document read at a size larger than it, then given a version
   * larger than that size: scaled at its next read, one item left for that
   * size, and the read after it calls no resize.
   */
  public void testStoredSourceGivenALargerVersionIsScaledAtItsNextRead() throws Exception {
    String documentId = UUID.randomUUID().toString();
    String thumbnailId = STORED_SOURCE_TYPE + documentId;
    storedSourcePlugin.set(png(50, 40), "image/png", new Date(System.currentTimeMillis() - 60000));
    imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 100, 100);

    storedSourcePlugin.set(png(400, 300), "image/png", new Date());
    FileItem scaled = imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 100, 100);

    assertNotNull(scaled.getFileInfo().getId());
    verify(fileService, times(1)).writeFile(any());
    verify(metadataService, times(1)).deleteMetadataItem(anyLong(), eq(false));
    verify(metadataService, never()).deleteMetadataItem(anyLong(), anyLong());
    MetadataItem item = getSingleItem(thumbnailId, 100, 100);
    assertNull(item.getProperties().get(ImageThumbnailServiceImpl.THUMBNAIL_UNSCALED_PROPERTY));
    assertEquals(scaled.getFileInfo().getId().toString(), item.getParentObjectId());

    FileItem answer = imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 100, 100);

    assertEquals(scaled.getFileInfo().getId(), answer.getFileInfo().getId());
    verify(imageResizeService, times(2)).scaleImage(any(), anyInt(), anyInt(), anyBoolean(), anyBoolean());
  }

  /**
   * After a rename of an image document smaller than the size read (its date
   * changes, not its bytes): the next read decodes it once, the one after
   * calls no resize, one item left for that size, keeping the new date.
   */
  public void testStoredSourceWithANewDateIsDecodedOnceMore() throws Exception {
    String documentId = UUID.randomUUID().toString();
    String thumbnailId = STORED_SOURCE_TYPE + documentId;
    byte[] image = png(50, 40);
    storedSourcePlugin.set(image, "image/png", new Date(System.currentTimeMillis() - 60000));
    imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 100, 100);

    Date renamedDate = new Date();
    storedSourcePlugin.set(image, "image/png", renamedDate);
    imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 100, 100);
    FileItem answer = imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 100, 100);

    assertUnstoredSource(answer, image, renamedDate);
    verify(imageResizeService, times(2)).scaleImage(any(), anyInt(), anyInt(), anyBoolean(), anyBoolean());
    MetadataItem item = getSingleItem(thumbnailId, 100, 100);
    assertEquals(String.valueOf(renamedDate.getTime()),
                 item.getProperties().get(ImageThumbnailServiceImpl.THUMBNAIL_SOURCE_DATE_PROPERTY));
    verify(fileService, never()).writeFile(any());
  }

  /**
   * An item deleted by a concurrent read while the outcome is recorded again
   * is skipped: the new outcome is written, and the newest item is the one
   * read next.
   */
  public void testConcurrentlyDeletedItemIsSkippedAndTheNewestItemIsRead() throws Exception {
    String documentId = UUID.randomUUID().toString();
    String thumbnailId = STORED_SOURCE_TYPE + documentId;
    storedSourcePlugin.set(png(50, 40), "image/png", new Date(System.currentTimeMillis() - 60000));
    imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 100, 100);
    doThrow(new ObjectNotFoundException("deleted concurrently")).when(metadataService).deleteMetadataItem(anyLong(), eq(false));

    storedSourcePlugin.set(png(400, 300), "image/png", new Date());
    FileItem scaled = imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 100, 100);

    assertNotNull(scaled.getFileInfo().getId());
    assertEquals(2, getItems(thumbnailId, 100, 100).size());
    FileItem answer = imageThumbnailService.getOrCreateThumbnail(STORED_SOURCE_TYPE, documentId, "john", 100, 100);
    assertEquals(scaled.getFileInfo().getId(), answer.getFileInfo().getId());
    assertEquals(scaled.getFileInfo().getId(), imageThumbnailService.getThumbnail(thumbnailId, 100, 100).getFileInfo().getId());
    verify(imageResizeService, times(2)).scaleImage(any(), anyInt(), anyInt(), anyBoolean(), anyBoolean());
  }

  /**
   * social's file plugin reads a source with no date: its flag stays, the read
   * is answered with the read's time, and the next read calls no resize.
   */
  public void testFilePluginSourceWithNoDateKeepsItsFlag() throws Exception {
    FileItem file = writeFile("testAvatar", "image/png", readTestPng());
    String fileId = Long.toString(file.getFileInfo().getId());

    FileItem answer = imageThumbnailService.getOrCreateThumbnail(FileThumbnailPlugin.FILE_TYPE, fileId, "john", 500, 500);
    FileItem secondAnswer = imageThumbnailService.getOrCreateThumbnail(FileThumbnailPlugin.FILE_TYPE, fileId, "john", 500, 500);

    assertNull(answer.getFileInfo().getId());
    assertNotNull(answer.getFileInfo().getUpdatedDate());
    assertTrue(Arrays.equals(file.getAsByte(), secondAnswer.getAsByte()));
    assertNotNull(secondAnswer.getFileInfo().getUpdatedDate());
    MetadataItem item = getSingleItem(fileId, 500, 500);
    assertEquals("true", item.getProperties().get(ImageThumbnailServiceImpl.THUMBNAIL_UNSCALED_PROPERTY));
    assertNull(item.getProperties().get(ImageThumbnailServiceImpl.THUMBNAIL_SOURCE_DATE_PROPERTY));
    verify(imageResizeService, times(1)).scaleImage(any(), anyInt(), anyInt(), anyBoolean(), anyBoolean());
    verify(fileService, never()).writeFile(any());
  }

  /**
   * social's file plugin answers the file's updater only: another user is
   * refused, for a size already stored and for a new one.
   */
  public void testFilePluginRefusesAUserOtherThanTheUpdater() throws Exception {
    FileItem file = writeFile("testAvatar", "image/png", readTestPng());
    String fileId = Long.toString(file.getFileInfo().getId());
    assertNotNull(imageThumbnailService.getOrCreateThumbnail(FileThumbnailPlugin.FILE_TYPE, fileId, "john", 45, 45));

    assertThrows(IllegalArgumentException.class,
                 () -> imageThumbnailService.getOrCreateThumbnail(FileThumbnailPlugin.FILE_TYPE, fileId, "mary", 45, 45));
    assertThrows(IllegalArgumentException.class,
                 () -> imageThumbnailService.getOrCreateThumbnail(FileThumbnailPlugin.FILE_TYPE, fileId, "mary", 60, 60));
    assertEquals(0, getItems(fileId, 60, 60).size());

    FileThumbnailPlugin fileThumbnailPlugin = new FileThumbnailPlugin();
    assertTrue(fileThumbnailPlugin.hasAccessPermission(fileId, "john"));
    assertFalse(fileThumbnailPlugin.hasAccessPermission(fileId, null));
    assertFalse(fileThumbnailPlugin.hasAccessPermission("notAnId", "john"));
    assertFalse(fileThumbnailPlugin.hasAccessPermission(Long.toString(Long.MAX_VALUE), "john"));
  }

  /**
   * deleteThumbnails removes the items recording an unscaled source with the
   * others, and deletes no file: the source stays readable.
   */
  public void testDeleteThumbnailsRemovesUnscaledItemsAndNoFile() throws Exception {
    FileItem png = writeFile("icon.png", "image/png", png(128, 128));
    long pngId = png.getFileInfo().getId();
    imageThumbnailService.getOrCreateThumbnail(png, 192, 192);
    imageThumbnailService.getOrCreateThumbnail(png, 64, 64);
    assertEquals(2, getItems(Long.toString(pngId), -1, -1).size());

    imageThumbnailService.deleteThumbnails(pngId);

    assertEquals(0, getItems(Long.toString(pngId), -1, -1).size());
    assertTrue(Arrays.equals(png.getAsByte(), fileService.getFile(pngId).getAsByte()));
  }

  private void assertUnstoredSource(FileItem answer, byte[] source, Date sourceDate) {
    assertNull(answer.getFileInfo().getId());
    assertTrue(Arrays.equals(source, answer.getAsByte()));
    assertEquals(source.length, answer.getFileInfo().getSize());
    assertEquals(sourceDate, answer.getFileInfo().getUpdatedDate());
  }

  private MetadataItem getSingleItem(String id, int width, int height) {
    List<MetadataItem> items = getItems(id, width, height);
    assertEquals(1, items.size());
    return items.get(0);
  }

  /**
   * @return the thumbnail items of an id for a size, or for every size when
   *         the width is negative
   */
  private List<MetadataItem> getItems(String id, int width, int height) {
    return metadataService.getMetadataItemsByMetadataTypeAndObject(new MetadataType(5, "thumbnail").getName(),
                                                                   new ThumbnailObject("file", id))
                          .stream()
                          .filter(item -> width < 0
                                          || (String.valueOf(width).equals(item.getProperties().get("width"))
                                              && String.valueOf(height).equals(item.getProperties().get("height"))))
                          .toList();
  }

  private FileItem writeFile(String name, String mimeType, byte[] content) throws Exception {
    FileItem fileItem = new FileItem(null,
                                     name,
                                     mimeType,
                                     "social",
                                     content.length,
                                     new Date(),
                                     userIdentity.getRemoteId(),
                                     false,
                                     new ByteArrayInputStream(content));
    // Written through the container's service, so that the spy counts the
    // thumbnails only
    return getContainer().getComponentInstanceOfType(FileService.class).writeFile(fileItem);
  }

  private byte[] readTestPng() throws Exception {
    File file = new File(getClass().getClassLoader().getResource("test.png").getFile());
    return Files.readAllBytes(file.toPath());
  }

  private static byte[] png(int width, int height) throws Exception {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    Random random = new Random(width * 31L + height);
    for (int x = 0; x < width; x++) {
      for (int y = 0; y < height; y++) {
        image.setRGB(x, y, random.nextInt(0xFFFFFF));
      }
    }
    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
    ImageIO.write(image, "png", outputStream);
    return outputStream.toByteArray();
  }

  /**
   * A plugin whose source is the stored file, as documents' image plugin
   */
  private static class StoredSourcePlugin extends ImageThumbnailPlugin implements StoredSourceThumbnailPlugin {

    private byte[] content;

    private String mimeType;

    private Date   updatedDate;

    void set(byte[] content, String mimeType, Date updatedDate) {
      this.content = content;
      this.mimeType = mimeType;
      this.updatedDate = updatedDate;
    }

    @Override
    public String getFileType() {
      return STORED_SOURCE_TYPE;
    }

    @Override
    public FileContent getImage(String fileId, String username) {
      return new FileContent(fileId, "image", mimeType, new ByteArrayInputStream(content), updatedDate);
    }

    @Override
    public boolean hasAccessPermission(String fileId, String username) {
      return "john".equals(username);
    }
  }

  /**
   * A plugin answering an image derived from its source, as onlyoffice's
   * conversion
   */
  private static class DerivedPlugin extends ImageThumbnailPlugin {

    private byte[] content;

    private String mimeType;

    private int    reads;

    void set(byte[] content, String mimeType) {
      this.content = content;
      this.mimeType = mimeType;
    }

    @Override
    public String getFileType() {
      return DERIVED_TYPE;
    }

    @Override
    public FileContent getImage(String fileId, String username) {
      reads++;
      return new FileContent(fileId, "office.docx", mimeType, new ByteArrayInputStream(content));
    }

    @Override
    public boolean hasAccessPermission(String fileId, String username) {
      return "john".equals(username);
    }
  }
}
