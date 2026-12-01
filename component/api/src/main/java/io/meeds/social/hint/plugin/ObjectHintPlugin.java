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
package io.meeds.social.hint.plugin;

import java.util.List;
import java.util.Locale;

import org.exoplatform.services.security.Identity;

/**
 * A hint about one object, from an add-on that holds data about objects of
 * another add-on (for instance the values of a form attached to a file): a
 * short line telling a reader of the object, such as the assistant given the
 * object's text, that more is known about it and how to read it.
 * <p>
 * A host that shows an object to a reader asks
 * {@code io.meeds.social.hint.service.ObjectHintService#getHints} and adds
 * the lines it returns beside the object; it never calls a contributor itself.
 * A hint names where the data is, never the data: the reader reads it with its
 * own tools and rights.
 * <p>
 * A contributor is a Spring {@code @Service} with an explicit, unique bean
 * name, non-final, looked up by type when a host asks; it carries no business
 * logic and delegates to its add-on's service layer.
 *
 * @since 8.0
 */
public interface ObjectHintPlugin {

  /**
   * The type of the objects this contributor gives hints about, as the host
   * names it, for instance {@code document} for a file.
   *
   * @return the object type, never null
   */
  String getObjectType();

  /**
   * The hints about one object for one viewer. Called on the host's thread,
   * once per object shown: the contributor answers only from what the viewer
   * may see, quickly, and an empty list, never an exception, when it has
   * nothing or its backend is unavailable. The service skips a contributor
   * that throws a {@code RuntimeException}; an {@code Error} is not caught.
   *
   * @param objectId the object's id, as the host names it
   * @param viewer the identity of the user the object is shown to
   * @param locale the viewer's locale, null when the host has none
   * @return the hint lines, never null
   */
  List<String> getHints(String objectId, Identity viewer, Locale locale);

}
