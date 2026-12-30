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

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

import org.apache.commons.io.IOUtils;

import org.exoplatform.commons.file.model.FileInfo;
import org.exoplatform.commons.file.model.FileItem;
import org.exoplatform.commons.file.services.FileService;
import org.exoplatform.commons.file.services.FileStorageException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.thumbnail.ImageResizeService;
import org.exoplatform.services.thumbnail.ImageThumbnailService;
import org.exoplatform.social.common.ObjectAlreadyExistsException;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataKey;
import org.exoplatform.social.metadata.model.MetadataType;
import org.exoplatform.social.metadata.thumbnail.model.ThumbnailObject;

import io.meeds.portal.thumbnail.model.FileContent;
import io.meeds.portal.thumbnail.plugin.ImageThumbnailPlugin;
import io.meeds.social.image.plugin.FileThumbnailPlugin;

/**
 * Keeps thumbnails in the file storage, one per source, width and height.
 * <p>
 * Without a resizer of the caller's own, each side above 0 is rounded up to 50,
 * 100, 192, 250, 400, 600, 800, 1200 or 1600, a side over 1600 gives 1600, 0
 * leaves that side free and a negative side is refused with an
 * {@link IllegalArgumentException}, at creation and at lookup alike. A width
 * asked above the height that rounds up to the same side takes that side plus
 * 1, so the resizer still fits the width. When the resizer gives back the bytes
 * of a stored file it was given, no file is stored: the thumbnail is recorded
 * as the original file, which is returned. A content that isn't a stored file
 * is stored as the resizer answers it.
 */
public class ImageThumbnailServiceImpl implements ImageThumbnailService {

  private static final Log LOG = ExoLogger.getExoLogger(ImageThumbnailService.class);

  private static final MetadataType THUMBNAIL_METADATA_TYPE   = new MetadataType(5, "thumbnail");

  private static final String       SOCIAL_NAME_SPACE         = "social";

  private static final String       THUMBNAIL_OBJECT_TYPE     = "file";

  private static final String       THUMBNAIL_WIDTH_PROPERTY  = "width";

  private static final String       THUMBNAIL_HEIGHT_PROPERTY = "height";

  /** The sides a thumbnail of the platform's resizer has, smallest first */
  private static final int[]        THUMBNAIL_SIDES           = { 50, 100, 192, 250, 400, 600, 800, 1200, 1600 };

  private final MetadataService     metadataService;

  private final FileService         fileService;

  private final ImageResizeService  imageResizeService;

  private static final Map<String, ImageThumbnailPlugin> imageThumbnailPlugins = new HashMap<>();

  public ImageThumbnailServiceImpl(MetadataService metadataService,
                                   FileService fileService,
                                   ImageResizeService imageResizeService) {
    this.metadataService = metadataService;
    this.fileService = fileService;
    this.imageResizeService = imageResizeService;
  }

  @Override
  public void addPlugin(ImageThumbnailPlugin imageThumbnailPlugin) {
    imageThumbnailPlugins.put(imageThumbnailPlugin.getFileType(), imageThumbnailPlugin);
  }

  @Override
  public void removePlugin(String fileType) {
    imageThumbnailPlugins.remove(fileType);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public FileItem getOrCreateThumbnail(FileItem file, int width, int height) throws Exception {
    if (file == null) {
      throw new IllegalArgumentException("file argument is mandatory");
    }
    if (width == 0 && height == 0) {
      return file;
    }
    FileInfo fileInfo = file.getFileInfo();
    try {
      return getOrCreateThumbnail(null, file, width, height);
    } catch (FileStorageException e) {
      LOG.warn("Error while getting thumbnail for image with file Id {}, original Image will be returned",
              fileInfo.getId(), e);
      return file;
    }
  }

  @Override
  public FileItem getOrCreateThumbnail(ImageResizeService resizeSupplier, FileItem file, int width, int height) throws Exception {
    if (file == null) {
      throw new IllegalArgumentException("file argument is mandatory");
    }
    if (width == 0 && height == 0) {
      return file;
    }
    // a caller with a resizer of its own keeps the sizes it asks for
    boolean platformResize = resizeSupplier == null;
    int[] size = platformResize ? toThumbnailSize(width, height) : new int[] { width, height };
    int thumbnailWidth = size[0];
    int thumbnailHeight = size[1];
    FileInfo fileInfo = file.getFileInfo();
    FileItem thumbnail = findThumbnail(Long.toString(fileInfo.getId()), thumbnailWidth, thumbnailHeight);
    if (thumbnail != null) {
      return thumbnail;
    } else {
      FileContent fileContent = new FileContent(Long.toString(fileInfo.getId()), fileInfo.getName(), fileInfo.getMimetype(), file.getAsStream());
      return createThumbnail(platformResize ? imageResizeService : resizeSupplier,
              Long.toString(fileInfo.getId()),
              fileContent,
              file.getFileInfo().getUpdater(),
              thumbnailWidth,
              thumbnailHeight,
              platformResize ? () -> file : null);
    }
  }

  @Override
  public FileItem getOrCreateThumbnail(String fileType, String id, String userName, int width, int height) throws Exception {
    int[] size = toThumbnailSize(width, height);
    int thumbnailWidth = size[0];
    int thumbnailHeight = size[1];
    ImageThumbnailPlugin imageThumbnailPlugin = imageThumbnailPlugins.get(fileType);
    if (!imageThumbnailPlugin.hasAccessPermission(id, userName)) {
      throw new IllegalArgumentException("Error checking access rights for on document'" + id + "' fro user " + userName);
    }
    String thumnailId = fileType.equals(FileThumbnailPlugin.FILE_TYPE) ? id : fileType + id;
    FileItem thumbnail = findThumbnail(thumnailId, thumbnailWidth, thumbnailHeight);
    if (thumbnail != null) {
      return thumbnail;
    } else {
      if (imageThumbnailPlugin != null) {
        FileContent fileContent = imageThumbnailPlugin.getImage(id, userName);
        if (fileContent != null) {
          // only the file type reads a stored file, which has an item of its own
          Callable<FileItem> originalFile = fileType.equals(FileThumbnailPlugin.FILE_TYPE) ? () -> fileService.getFile(Long.parseLong(id))
                                                                                          : null;
          return createThumbnail(imageResizeService,
                                 thumnailId,
                                 fileContent,
                                 userName,
                                 thumbnailWidth,
                                 thumbnailHeight,
                                 originalFile);
        }
        return null;
      }
    }
    return null;
  }

  @Override
  public FileItem getThumbnail(String id, int width, int height) throws Exception {
    int[] size = toThumbnailSize(width, height);
    return findThumbnail(id, size[0], size[1]);
  }

  /**
   * @return the thumbnail recorded at exactly these sides, null when there is
   *         none
   */
  private FileItem findThumbnail(String id, int width, int height) throws Exception {
    // one statement, whatever the number of sizes recorded: the items come with
    // their properties, in the order of the read of a single object
    List<MetadataItem> metadataItemList =
                                        metadataService.getMetadataItemsByMetadataTypeAndObjectIds(THUMBNAIL_METADATA_TYPE.getName(),
                                                                                                   THUMBNAIL_OBJECT_TYPE,
                                                                                                   Collections.singletonList(id));
    List<MetadataItem> items = metadataItemList.stream()
                                               .filter(metadataItem -> metadataItem.getProperties() != null
                                                       && metadataItem.getProperties()
                                                       .get(THUMBNAIL_WIDTH_PROPERTY)
                                                       .equals(String.valueOf(width))
                                                       && metadataItem.getProperties()
                                                       .get(THUMBNAIL_HEIGHT_PROPERTY)
                                                       .equals(String.valueOf(height)))
                                               .toList();
    if (!items.isEmpty()) {
      long fileId = Long.parseLong(items.get(0).getParentObjectId());
      try {
        return fileService.getFile(fileId);
      } catch (FileStorageException e) {
        LOG.warn("Error while getting thumbnail for image with file Id {}, original Image will be returned",
                 fileId,
                 e.getMessage());
        return null;
      }
    }
    return null;
  }

  @Override
  public FileItem createThumbnail(String id, FileContent fileContent, String userName, int width, int height) throws Exception {
    int[] size = toThumbnailSize(width, height);
    return createThumbnail(imageResizeService, id, fileContent, userName, size[0], size[1], null);
  }

  /**
   * @return the width and the height of the thumbnail the platform's resizer
   *         makes for the size asked
   */
  private static int[] toThumbnailSize(int width, int height) {
    int thumbnailWidth = toThumbnailSide(width);
    int thumbnailHeight = toThumbnailSide(height);
    // the resizer fits the width of a size wider than high: keep it so
    if (width > height && thumbnailWidth == thumbnailHeight) {
      thumbnailWidth++;
    }
    return new int[] { thumbnailWidth, thumbnailHeight };
  }

  private static int toThumbnailSide(int side) {
    if (side < 0) {
      throw new IllegalArgumentException("A thumbnail side can't be negative: " + side);
    }
    if (side == 0) {
      return 0;
    }
    return Arrays.stream(THUMBNAIL_SIDES)
                 .filter(listed -> side <= listed)
                 .findFirst()
                 .orElse(THUMBNAIL_SIDES[THUMBNAIL_SIDES.length - 1]);
  }

  /**
   * @param originalFile reads the stored file the content comes from, null when
   *          the content isn't a stored file or is stored whatever the resizer
   *          answers
   */
  private FileItem createThumbnail(ImageResizeService resizeSupplier,
                                   String id,
                                   FileContent fileContent,
                                   String userName,
                                   int width,
                                   int height,
                                   Callable<FileItem> originalFile) throws Exception {
    byte[] source = IOUtils.toByteArray(fileContent.getContent());
    byte[] imageContent = resizeSupplier.scaleImage(source, width, height, false, false);
    if (originalFile != null && Arrays.equals(source, imageContent)) {
      FileItem original = originalFile.call();
      // recorded as its own thumbnail: deleting the thumbnails removes rows, never a file
      recordThumbnail(id, original.getFileInfo().getId(), width, height);
      return original;
    }
    FileItem thumbnail = new FileItem(null,
            fileContent.getName(),
            fileContent.getMimeType(),
            SOCIAL_NAME_SPACE,
            imageContent.length,
            new Date(),
            userName,
            false,
            new ByteArrayInputStream(imageContent));
    FileItem thumbnailFileItem = fileService.writeFile(thumbnail);
    recordThumbnail(id, thumbnailFileItem.getFileInfo().getId(), width, height);
    return thumbnailFileItem;
  }

  private void recordThumbnail(String id, long thumbnailFileId, int width, int height) throws ObjectAlreadyExistsException {
    ThumbnailObject thumbnailMetadataObject = new ThumbnailObject(THUMBNAIL_OBJECT_TYPE,
            id,
            Long.toString(thumbnailFileId));
    MetadataKey metadataKey = new MetadataKey(THUMBNAIL_METADATA_TYPE.getName(), THUMBNAIL_METADATA_TYPE.getName(), 0);
    Map<String, String> properties = new HashMap<>();
    properties.put(THUMBNAIL_WIDTH_PROPERTY, String.valueOf(width));
    properties.put(THUMBNAIL_HEIGHT_PROPERTY, String.valueOf(height));
    metadataService.createMetadataItem(thumbnailMetadataObject, metadataKey, properties);
  }

  @Override
  public void deleteThumbnails(Long fileId) {
    deleteThumbnails(FileThumbnailPlugin.FILE_TYPE, Long.toString(fileId));
  }

  @Override
  public void deleteThumbnails(String fileType, String fileId) {
    String thumnailId = fileType.equals(FileThumbnailPlugin.FILE_TYPE) ? fileId : fileType + fileId;
    ThumbnailObject thumbnailObject = new ThumbnailObject(THUMBNAIL_OBJECT_TYPE, thumnailId);
    metadataService.deleteMetadataItemsByMetadataTypeAndObject(THUMBNAIL_METADATA_TYPE.getName(), thumbnailObject);
  }
}
