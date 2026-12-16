/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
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
package io.meeds.social.image.plugin;

/**
 * Marks an {@link io.meeds.portal.thumbnail.plugin.ImageThumbnailPlugin} whose
 * {@code getImage} answers the stored file itself, not an image derived from
 * it (a conversion, a video frame).
 * <p>
 * For such a plugin, when the resize returns the source unscaled (no size,
 * an undecodable source, a size larger than the image, a heavier result, an
 * encoding failure), the thumbnail service stores no copy of it: it records
 * that outcome for the id and the size, and answers the plugin's bytes,
 * unstored, at each read, without resizing them again.
 * <p>
 * The {@link io.meeds.portal.thumbnail.model.FileContent} the plugin answers
 * carries the source's last-modified date when the source has one: a source
 * recorded unscaled is resized again only once that date changes. A plugin
 * whose source has no date keeps its record until its thumbnails are deleted.
 * <p>
 * A plugin that does not implement this interface keeps a stored copy of
 * whatever the resize returns.
 */
public interface StoredSourceThumbnailPlugin {
}
