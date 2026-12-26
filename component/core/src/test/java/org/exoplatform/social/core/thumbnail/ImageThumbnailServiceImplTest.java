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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.imageio.ImageIO;

import org.exoplatform.commons.file.model.FileInfo;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.services.thumbnail.ImageResizeService;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.manager.IdentityManager;
import org.exoplatform.social.core.test.AbstractCoreTest;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataType;
import org.exoplatform.social.metadata.thumbnail.model.ThumbnailObject;
import org.hibernate.Session;
import org.hibernate.stat.Statistics;

import io.meeds.portal.thumbnail.model.FileContent;
import io.meeds.portal.thumbnail.plugin.ImageThumbnailPlugin;

public class ImageThumbnailServiceImplTest extends AbstractCoreTest {

  private MetadataService           metadataService;

  private FileService               fileService;

  private ImageThumbnailServiceImpl imageThumbnailService;

  private Identity                  userIdentity;

  public void setUp() throws Exception {
    super.setUp();
    metadataService = getContainer().getComponentInstanceOfType(MetadataService.class);
    fileService = getContainer().getComponentInstanceOfType(FileService.class);
    identityManager = getContainer().getComponentInstanceOfType(IdentityManager.class);
    imageThumbnailService = new ImageThumbnailServiceImpl(metadataService,
                                                          fileService,
                                                          getContainer().getComponentInstanceOfType(ImageResizeService.class));
    userIdentity = identityManager.getOrCreateIdentity(OrganizationIdentityProvider.NAME, "john");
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

  public void testSidesAreRoundedUpToAListedSide() throws Exception {
    List<String> resized = new ArrayList<>();
    ImageThumbnailServiceImpl service = serviceResizingWith((image, width, height, fitExact, ultraQuality) -> {
      resized.add(width + "x" + height);
      return new byte[] { 1, 2, 3 };
    });
    int[][] sides = {
        { 1, 50 }, { 50, 50 }, { 51, 100 }, { 100, 100 }, { 101, 192 }, { 192, 192 }, { 193, 250 }, { 250, 250 },
        { 251, 400 }, { 400, 400 }, { 401, 600 }, { 600, 600 }, { 601, 800 }, { 800, 800 }, { 801, 1200 }, { 1200, 1200 },
        { 1201, 1600 }, { 1600, 1600 }, { 1601, 1600 }, { 2000, 1600 },
    };
    for (int[] side : sides) {
      service.getOrCreateThumbnail(storeImage(), side[0], side[0]);
      assertEquals(side[1] + "x" + side[1], resized.get(resized.size() - 1));
    }

    // 0 leaves the side free
    service.getOrCreateThumbnail(storeImage(), 0, 60);
    assertEquals("0x100", resized.get(resized.size() - 1));
    FileItem file = storeImage();
    service.getOrCreateThumbnail("file", id(file), userIdentity.getRemoteId(), 1426, 0);
    assertEquals("1600x0", resized.get(resized.size() - 1));
  }

  public void testAWidthAskedAboveTheHeightStaysAboveItOnceRounded() throws Exception {
    List<String> resized = new ArrayList<>();
    ImageThumbnailServiceImpl service = serviceResizingWith((image, width, height, fitExact, ultraQuality) -> {
      resized.add(width + "x" + height);
      return new byte[] { 1, 2, 3 };
    });
    int[][] sizes = {
        { 360, 340, 401, 400 }, { 301, 300, 401, 400 }, { 340, 360, 400, 400 }, { 300, 300, 400, 400 }, { 421, 420, 601, 600 },
        { 1590, 1580, 1601, 1600 },
    };
    for (int[] size : sizes) {
      resized.clear();
      FileItem file = storeImage();
      service.getOrCreateThumbnail(storeImage(), size[0], size[1]);
      service.getOrCreateThumbnail("file", id(file), userIdentity.getRemoteId(), size[0], size[1]);
      service.createThumbnail(id(storeImage()), content(file), userIdentity.getRemoteId(), size[0], size[1]);

      String expected = size[2] + "x" + size[3];
      assertEquals(List.of(expected, expected, expected), resized);
    }
  }

  public void testATallPictureAskedWiderThanHighCoversTheWidthAsked() throws Exception {
    BufferedImage picture = new BufferedImage(900, 1200, BufferedImage.TYPE_INT_RGB);
    Graphics2D graphics = picture.createGraphics();
    graphics.setPaint(new GradientPaint(0, 0, Color.BLUE, 900, 1200, Color.ORANGE));
    graphics.fillRect(0, 0, 900, 1200);
    graphics.dispose();
    ByteArrayOutputStream content = new ByteArrayOutputStream();
    ImageIO.write(picture, "png", content);

    FileItem thumbnail = imageThumbnailService.getOrCreateThumbnail(storeImage(content.toByteArray()), 360, 340);

    int width = ImageIO.read(new ByteArrayInputStream(thumbnail.getAsByte())).getWidth();
    assertTrue("width " + width, width >= 360);
  }

  public void testSizesOfTheSameStepStoreOneThumbnail() throws Exception {
    FileService storage = spy(fileService);
    ImageThumbnailServiceImpl service = serviceResizingWith(storage, (image, width, height, fitExact, ultraQuality) -> {
      return new byte[] { 1, 2, 3 };
    });
    FileItem file = storeImage();

    FileItem first = service.getOrCreateThumbnail(file, 60, 60);
    FileItem second = service.getOrCreateThumbnail(file, 80, 100);
    FileItem third = service.getOrCreateThumbnail("file", id(file), userIdentity.getRemoteId(), 99, 100);

    assertEquals(first.getFileInfo().getId(), second.getFileInfo().getId());
    assertEquals(first.getFileInfo().getId(), third.getFileInfo().getId());
    verify(storage, times(1)).writeFile(any());
    List<MetadataItem> items = thumbnailsOf(id(file));
    assertEquals(1, items.size());
    assertEquals("100", items.get(0).getProperties().get("width"));
    assertEquals("100", items.get(0).getProperties().get("height"));
  }

  public void testASizeOverTheImageStoresNoFile() throws Exception {
    FileService storage = spy(fileService);
    ImageResizeService platform = getContainer().getComponentInstanceOfType(ImageResizeService.class);
    List<String> resized = new ArrayList<>();
    ImageThumbnailServiceImpl service = serviceResizingWith(storage, (image, width, height, fitExact, ultraQuality) -> {
      resized.add(width + "x" + height);
      return platform.scaleImage(image, width, height, fitExact, ultraQuality);
    });
    FileItem file = storeImage();

    FileItem thumbnail = service.getOrCreateThumbnail(file, 400, 400);
    FileItem thumbnailByType = service.getOrCreateThumbnail("file", id(file), userIdentity.getRemoteId(), 2000, 2000);
    FileItem thumbnailWithoutSize = service.getOrCreateThumbnail("file", id(file), userIdentity.getRemoteId(), 0, 0);

    assertSame(file, thumbnail);
    assertEquals(file.getFileInfo().getId(), thumbnailByType.getFileInfo().getId());
    assertEquals(file.getFileInfo().getId(), thumbnailWithoutSize.getFileInfo().getId());
    assertEquals(List.of("400x400", "1600x1600", "0x0"), resized);

    // asked again, the recorded size answers the original without a resize
    assertEquals(file.getFileInfo().getId(), service.getOrCreateThumbnail(file, 400, 400).getFileInfo().getId());
    assertEquals(file.getFileInfo().getId(),
                 service.getOrCreateThumbnail("file", id(file), userIdentity.getRemoteId(), 2000, 2000).getFileInfo().getId());
    assertEquals(3, resized.size());

    verify(storage, never()).writeFile(any());
    List<MetadataItem> items = thumbnailsOf(id(file));
    assertEquals(3, items.size());
    items.forEach(item -> assertEquals(id(file), item.getParentObjectId()));

    service.deleteThumbnails(file.getFileInfo().getId());
    assertEquals(0, thumbnailsOf(id(file)).size());
    assertNotNull(fileService.getFile(file.getFileInfo().getId()));
  }

  public void testAThumbnailIsFoundAtTheSizeItWasAskedAt() throws Exception {
    ImageThumbnailServiceImpl service = serviceResizingWith((image, width, height, fitExact, ultraQuality) -> {
      return new byte[] { 1, 2, 3 };
    });
    int[][] sizes = { { 300, 300 }, { 360, 340 } };
    for (int[] size : sizes) {
      String objectId = id(storeImage());
      FileItem created = service.createThumbnail(objectId,
                                                 content(storeImage()),
                                                 userIdentity.getRemoteId(),
                                                 size[0],
                                                 size[1]);

      FileItem found = service.getThumbnail(objectId, size[0], size[1]);

      assertNotNull(found);
      assertEquals(created.getFileInfo().getId(), found.getFileInfo().getId());
    }
  }

  public void testANegativeSideIsRefused() throws Exception {
    FileItem file = storeImage();
    String fileId = id(file);
    String userName = userIdentity.getRemoteId();

    assertThrows(IllegalArgumentException.class, () -> imageThumbnailService.getOrCreateThumbnail(file, -1, 100));
    assertThrows(IllegalArgumentException.class, () -> imageThumbnailService.getOrCreateThumbnail(file, 100, -1));
    assertThrows(IllegalArgumentException.class, () -> imageThumbnailService.getOrCreateThumbnail(file, -1, 0));
    assertThrows(IllegalArgumentException.class,
                 () -> imageThumbnailService.getOrCreateThumbnail("file", fileId, userName, 0, -5));
    assertThrows(IllegalArgumentException.class,
                 () -> imageThumbnailService.createThumbnail(fileId, content(file), userName, -5, 5));
    assertThrows(IllegalArgumentException.class, () -> imageThumbnailService.getThumbnail(fileId, -1, 100));
    assertEquals(0, thumbnailsOf(fileId).size());
  }

  public void testAResizerOfTheCallerKeepsItsSizes() throws Exception {
    List<String> resized = new ArrayList<>();
    ImageResizeService resizer = (image, width, height, fitExact, ultraQuality) -> {
      resized.add(width + "x" + height);
      return image;
    };
    FileItem file = storeImage();

    FileItem thumbnail = imageThumbnailService.getOrCreateThumbnail(resizer, file, 45, 45);
    FileItem found = imageThumbnailService.getOrCreateThumbnail(resizer, file, 45, 45);

    assertEquals(thumbnail.getFileInfo().getId(), found.getFileInfo().getId());
    assertEquals(List.of("45x45"), resized);
    assertFalse(file.getFileInfo().getId().equals(thumbnail.getFileInfo().getId()));
    assertEquals(1, thumbnailsOf(id(file)).size());
    assertEquals("45", thumbnailsOf(id(file)).get(0).getProperties().get("width"));
  }

  public void testAContentThatIsNoStoredFileIsStoredAtAListedSize() throws Exception {
    ImageThumbnailServiceImpl service = serviceResizingWith((image, width, height, fitExact, ultraQuality) -> image);
    FileItem file = storeImage();
    String documentId = "document-" + id(file);
    ImageThumbnailPlugin plugin = new ImageThumbnailPlugin() {
      @Override
      public String getFileType() {
        return "thumbnailTest";
      }

      @Override
      public FileContent getImage(String contentId, String userName) {
        return content(file);
      }
    };
    service.addPlugin(plugin);
    try {
      FileItem thumbnail = service.getOrCreateThumbnail("thumbnailTest", documentId, userIdentity.getRemoteId(), 300, 300);
      FileItem created = service.createThumbnail("created-" + documentId, content(file), userIdentity.getRemoteId(), 260, 260);

      assertNotNull(thumbnail.getFileInfo().getId());
      assertNotNull(created.getFileInfo().getId());
      assertEquals("400", thumbnailsOf("thumbnailTest" + documentId).get(0).getProperties().get("width"));
      assertEquals("400", thumbnailsOf("created-" + documentId).get(0).getProperties().get("width"));
    } finally {
      service.removePlugin("thumbnailTest");
    }
  }

  public void testAThumbnailIsFoundWithTheSameStatementsWhateverTheSizesRecorded() throws Exception {
    ImageThumbnailServiceImpl service = serviceResizingWith((image, width, height, fitExact, ultraQuality) -> {
      return new byte[] { 1, 2, 3 };
    });
    String oneSize = id(storeImage());
    service.createThumbnail(oneSize, content(storeImage()), userIdentity.getRemoteId(), 50, 50);
    String fiveSizes = id(storeImage());
    for (int side : new int[] { 50, 100, 192, 250, 400 }) {
      service.createThumbnail(fiveSizes, content(storeImage()), userIdentity.getRemoteId(), side, side);
    }

    // a fresh persistence context for each read: nothing is answered from it
    restartTransaction();
    long before = countPreparedStatements();
    assertNotNull(service.getThumbnail(oneSize, 50, 50));
    long statementsForOneSize = countPreparedStatements() - before;

    restartTransaction();
    before = countPreparedStatements();
    assertNotNull(service.getThumbnail(fiveSizes, 400, 400));
    assertEquals(statementsForOneSize, countPreparedStatements() - before);
  }

  public void testTheLatestThumbnailRecordedAtASizeIsTheOneFound() throws Exception {
    ImageThumbnailServiceImpl service = serviceResizingWith((image, width, height, fitExact, ultraQuality) -> {
      return new byte[] { 1, 2, 3 };
    });
    String objectId = id(storeImage());
    service.createThumbnail(objectId, content(storeImage()), userIdentity.getRemoteId(), 50, 50);
    FileItem latest = service.createThumbnail(objectId, content(storeImage()), userIdentity.getRemoteId(), 50, 50);
    restartTransaction();

    assertEquals(latest.getFileInfo().getId(), service.getThumbnail(objectId, 50, 50).getFileInfo().getId());
  }

  private long countPreparedStatements() {
    Statistics statistics = getContainer().getComponentInstanceOfType(EntityManagerService.class)
                                          .getEntityManager()
                                          .unwrap(Session.class)
                                          .getSessionFactory()
                                          .getStatistics();
    statistics.setStatisticsEnabled(true);
    return statistics.getPrepareStatementCount();
  }

  private ImageThumbnailServiceImpl serviceResizingWith(ImageResizeService resizer) {
    return serviceResizingWith(fileService, resizer);
  }

  private ImageThumbnailServiceImpl serviceResizingWith(FileService storage, ImageResizeService resizer) {
    return new ImageThumbnailServiceImpl(metadataService, storage, resizer);
  }

  private FileItem storeImage() throws Exception {
    File file = new File(getClass().getClassLoader().getResource("test.png").getFile());
    return storeImage(Files.readAllBytes(file.toPath()));
  }

  private FileItem storeImage(byte[] content) throws Exception {
    return fileService.writeFile(new FileItem(null,
                                              "testAvatar",
                                              "image/png",
                                              "social",
                                              content.length,
                                              new Date(),
                                              userIdentity.getRemoteId(),
                                              false,
                                              new ByteArrayInputStream(content)));
  }

  private FileContent content(FileItem file) {
    return new FileContent(id(file), file.getFileInfo().getName(), file.getFileInfo().getMimetype(), file.getAsStream());
  }

  private String id(FileItem file) {
    return Long.toString(file.getFileInfo().getId());
  }

  private List<MetadataItem> thumbnailsOf(String objectId) {
    return metadataService.getMetadataItemsByMetadataTypeAndObject("thumbnail", new ThumbnailObject("file", objectId));
  }
}
