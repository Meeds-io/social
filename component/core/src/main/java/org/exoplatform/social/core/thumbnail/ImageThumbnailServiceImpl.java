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
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.exception.ObjectNotFoundException;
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
import io.meeds.social.image.plugin.StoredSourceThumbnailPlugin;

/**
 * Stores, per object id and size, the thumbnail the resize produced, as a
 * file of the file service pointed to by a thumbnail metadata item.
 * <p>
 * When the source is the stored file itself (the {@link FileItem} entry
 * points, and the plugins implementing {@link StoredSourceThumbnailPlugin})
 * and the resize returns it unscaled, no copy is stored: a thumbnail metadata
 * item flagged {@link #THUMBNAIL_UNSCALED_PROPERTY} records that outcome,
 * keeping the source's last-modified date, so that the source is not decoded
 * again at the next read. Its parent is the source file's id for a
 * {@link FileItem} source, none for a plugin's, whose bytes are answered
 * unstored until the source's date changes.
 */
public class ImageThumbnailServiceImpl implements ImageThumbnailService {

  /**
   * Property of a thumbnail metadata item recording that the source was not
   * scaled at that size and that no copy of it is stored
   */
  public static final String THUMBNAIL_UNSCALED_PROPERTY    = "unscaled";

  /**
   * Property of an unscaled thumbnail metadata item keeping the source's
   * last-modified date, in milliseconds; absent when the source has none
   */
  public static final String THUMBNAIL_SOURCE_DATE_PROPERTY = "sourceUpdatedDate";

  private static final Log LOG = ExoLogger.getExoLogger(ImageThumbnailService.class);

  private static final MetadataType THUMBNAIL_METADATA_TYPE   = new MetadataType(5, "thumbnail");

  private static final String       SOCIAL_NAME_SPACE         = "social";

  private static final String       THUMBNAIL_OBJECT_TYPE     = "file";

  private static final String       THUMBNAIL_WIDTH_PROPERTY  = "width";

  private static final String       THUMBNAIL_HEIGHT_PROPERTY = "height";

  private static final Map<String, ImageThumbnailPlugin> imageThumbnailPlugins = new HashMap<>();

  private final MetadataService     metadataService;

  private final FileService         fileService;

  private final ImageResizeService  imageResizeService;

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

  /**
   * {@inheritDoc} When the resize returns the file unscaled, no copy is
   * stored and the file itself is answered, as for a 0x0 size.
   */
  @Override
  public FileItem getOrCreateThumbnail(ImageResizeService resizeSupplier, FileItem file, int width, int height) throws Exception {
    if (file == null) {
      throw new IllegalArgumentException("file argument is mandatory");
    }
    if (width == 0 && height == 0) {
      return file;
    }
    if (resizeSupplier == null) {
      resizeSupplier = imageResizeService;
    }
    FileInfo fileInfo = file.getFileInfo();
    String fileId = Long.toString(fileInfo.getId());
    FileItem thumbnail = getThumbnail(fileId, width, height);
    if (thumbnail != null) {
      return thumbnail;
    }
    byte[] source = IOUtils.toByteArray(file.getAsStream());
    byte[] imageContent = resizeSupplier.scaleImage(source, width, height, false, false);
    // The resize answers its input array itself when it did not scale it
    if (imageContent == source) {
      recordUnscaled(fileId, fileId, fileInfo.getUpdatedDate(), width, height);
      return file;
    }
    FileContent fileContent = new FileContent(fileId, fileInfo.getName(), fileInfo.getMimetype(), null);
    return storeThumbnail(fileId, fileContent, imageContent, fileInfo.getUpdater(), width, height);
  }

  /**
   * {@inheritDoc} For a plugin implementing
   * {@link StoredSourceThumbnailPlugin}, a source the resize returns unscaled
   * is answered unstored, with the source's last-modified date, or the read's
   * time when the source has none.
   */
  @Override
  public FileItem getOrCreateThumbnail(String fileType, String id, String userName, int width, int height) throws Exception {
    ImageThumbnailPlugin imageThumbnailPlugin = imageThumbnailPlugins.get(fileType);
    if (!imageThumbnailPlugin.hasAccessPermission(id, userName)) {
      throw new IllegalArgumentException("Error checking access rights for on document'" + id + "' fro user " + userName);
    }
    String thumbnailId = fileType.equals(FileThumbnailPlugin.FILE_TYPE) ? id : fileType + id;
    MetadataItem thumbnailItem = getNewestThumbnailItem(thumbnailId, width, height);
    boolean unscaledSource = thumbnailItem != null && isUnscaledWithNoFile(thumbnailItem);
    if (thumbnailItem != null && !unscaledSource) {
      FileItem thumbnail = readFile(thumbnailItem);
      if (thumbnail != null) {
        return thumbnail;
      }
    }
    FileContent fileContent = imageThumbnailPlugin.getImage(id, userName);
    if (fileContent == null) {
      return null;
    }
    // The source is read once, into the item answered when it is not scaled
    FileItem sourceItem = toUnstoredFileItem(fileContent, userName);
    byte[] source = sourceItem.getAsByte();
    if (unscaledSource && isSameSourceDate(thumbnailItem, fileContent.getUpdatedDate())) {
      return sourceItem;
    }
    byte[] imageContent = imageResizeService.scaleImage(source, width, height, false, false);
    if (unscaledSource) {
      deleteThumbnailItems(thumbnailId, width, height);
    }
    // The resize answers its input array itself when it did not scale it
    if (imageContent == source && imageThumbnailPlugin instanceof StoredSourceThumbnailPlugin) {
      recordUnscaled(thumbnailId, null, fileContent.getUpdatedDate(), width, height);
      return sourceItem;
    }
    return storeThumbnail(thumbnailId, fileContent, imageContent, userName, width, height);
  }

  /**
   * {@inheritDoc} An item recording that a plugin's source was not scaled
   * holds no file: none is answered for it. An item recording that a stored
   * file was not scaled answers that file.
   */
  @Override
  public FileItem getThumbnail(String id, int width, int height) throws Exception {
    MetadataItem thumbnailItem = getNewestThumbnailItem(id, width, height);
    return thumbnailItem == null ? null : readFile(thumbnailItem);
  }

  @Override
  public FileItem createThumbnail(String id, FileContent fileContent, String userName, int width, int height) throws Exception {
    byte[] imageContent = imageResizeService.scaleImage(IOUtils.toByteArray(fileContent.getContent()), width, height, false, false);
    return storeThumbnail(id, fileContent, imageContent, userName, width, height);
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

  private FileItem storeThumbnail(String id,
                                  FileContent fileContent,
                                  byte[] imageContent,
                                  String userName,
                                  int width,
                                  int height) throws Exception {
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
    FileInfo thumbnailFileInfo = thumbnailFileItem.getFileInfo();
    ThumbnailObject thumbnailMetadataObject = new ThumbnailObject(THUMBNAIL_OBJECT_TYPE,
            id,
            Long.toString(thumbnailFileInfo.getId()));
    metadataService.createMetadataItem(thumbnailMetadataObject, getThumbnailMetadataKey(), getSizeProperties(width, height));
    return thumbnailFileItem;
  }

  private void recordUnscaled(String id,
                              String sourceFileId,
                              Date sourceDate,
                              int width,
                              int height) throws ObjectAlreadyExistsException {
    Map<String, String> properties = getSizeProperties(width, height);
    properties.put(THUMBNAIL_UNSCALED_PROPERTY, Boolean.TRUE.toString());
    if (sourceDate != null) {
      properties.put(THUMBNAIL_SOURCE_DATE_PROPERTY, String.valueOf(sourceDate.getTime()));
    }
    metadataService.createMetadataItem(new ThumbnailObject(THUMBNAIL_OBJECT_TYPE, id, sourceFileId),
                                       getThumbnailMetadataKey(),
                                       properties);
  }

  /**
   * Deletes each thumbnail item of an id for a size, one by one, before a new
   * outcome is recorded for it. An item already deleted by a concurrent read
   * is skipped.
   */
  private void deleteThumbnailItems(String id, int width, int height) {
    for (MetadataItem thumbnailItem : getThumbnailItems(id, width, height)) {
      try {
        metadataService.deleteMetadataItem(thumbnailItem.getId(), false);
      } catch (ObjectNotFoundException e) {
        LOG.debug("Thumbnail item {} of {} already deleted", thumbnailItem.getId(), id);
      }
    }
  }

  /**
   * @return the thumbnail item of an id for a size created last, compared by
   *         creation date then by id, whatever the order the metadata storage
   *         lists them in
   */
  private MetadataItem getNewestThumbnailItem(String id, int width, int height) {
    return getThumbnailItems(id, width, height).stream()
                                               .max(Comparator.comparingLong(MetadataItem::getCreatedDate)
                                                              .thenComparingLong(MetadataItem::getId))
                                               .orElse(null);
  }

  private List<MetadataItem> getThumbnailItems(String id, int width, int height) {
    ThumbnailObject thumbnailObject = new ThumbnailObject(THUMBNAIL_OBJECT_TYPE, id);
    List<MetadataItem> metadataItemList =
                                        metadataService.getMetadataItemsByMetadataTypeAndObject(THUMBNAIL_METADATA_TYPE.getName(),
                                                                                                thumbnailObject);
    String widthValue = String.valueOf(width);
    String heightValue = String.valueOf(height);
    return metadataItemList.stream()
                           .filter(metadataItem -> metadataItem.getProperties() != null
                                                   && widthValue.equals(metadataItem.getProperties()
                                                                                    .get(THUMBNAIL_WIDTH_PROPERTY))
                                                   && heightValue.equals(metadataItem.getProperties()
                                                                                     .get(THUMBNAIL_HEIGHT_PROPERTY)))
                           .toList();
  }

  private FileItem readFile(MetadataItem thumbnailItem) throws Exception {
    if (StringUtils.isBlank(thumbnailItem.getParentObjectId())) {
      return null;
    }
    long fileId = Long.parseLong(thumbnailItem.getParentObjectId());
    try {
      return fileService.getFile(fileId);
    } catch (FileStorageException e) {
      LOG.warn("Error while getting thumbnail for image with file Id {}, original Image will be returned",
               fileId,
               e);
      return null;
    }
  }

  private boolean isUnscaledWithNoFile(MetadataItem thumbnailItem) {
    return Boolean.parseBoolean(thumbnailItem.getProperties().get(THUMBNAIL_UNSCALED_PROPERTY))
           && StringUtils.isBlank(thumbnailItem.getParentObjectId());
  }

  private boolean isSameSourceDate(MetadataItem thumbnailItem, Date sourceDate) {
    return Objects.equals(thumbnailItem.getProperties().get(THUMBNAIL_SOURCE_DATE_PROPERTY),
                          sourceDate == null ? null : String.valueOf(sourceDate.getTime()));
  }

  private FileItem toUnstoredFileItem(FileContent fileContent, String userName) throws Exception {
    FileItem fileItem = new FileItem(null,
                                     fileContent.getName(),
                                     fileContent.getMimeType(),
                                     SOCIAL_NAME_SPACE,
                                     0,
                                     fileContent.getUpdatedDate() == null ? new Date() : fileContent.getUpdatedDate(),
                                     userName,
                                     false,
                                     fileContent.getContent());
    fileItem.getFileInfo().setSize(Objects.requireNonNull(fileItem.getAsByte(), "Thumbnail plugin answered no content").length);
    return fileItem;
  }

  private MetadataKey getThumbnailMetadataKey() {
    return new MetadataKey(THUMBNAIL_METADATA_TYPE.getName(), THUMBNAIL_METADATA_TYPE.getName(), 0);
  }

  private Map<String, String> getSizeProperties(int width, int height) {
    Map<String, String> properties = new HashMap<>();
    properties.put(THUMBNAIL_WIDTH_PROPERTY, String.valueOf(width));
    properties.put(THUMBNAIL_HEIGHT_PROPERTY, String.valueOf(height));
    return properties;
  }
}
