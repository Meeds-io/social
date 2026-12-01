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
package io.meeds.social.hint.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.spi.ComponentAdapter;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;
import org.exoplatform.services.security.Identity;

import io.meeds.social.hint.plugin.ObjectHintPlugin;

/**
 * Collects the hints the {@link ObjectHintPlugin} contributors give about one
 * object, once, for every host: a host calls
 * {@link #getHints(String, String, Identity, Locale)} and adds the lines it
 * returns beside the object. Without a contributor for the object's type, it
 * answers an empty list and the host shows the object as before.
 *
 * @since 8.0
 */
@Service
public class ObjectHintService {

  /** The number of hint lines an object keeps, all contributors merged. */
  public static final int  MAX_HINTS       = 5;

  /** The length a hint line is cut at. */
  public static final int  MAX_HINT_LENGTH = 300;

  private static final Log LOG             = ExoLogger.getLogger(ObjectHintService.class);

  /**
   * Asks every contributor of an object type once for its hints about one
   * object, for one viewer.
   * <p>
   * The contributors are looked up by type at each call, kept when their
   * {@link ObjectHintPlugin#getObjectType()} is the given type, and called in
   * the order of their implementation's fully qualified class name, as
   * {@code io.meeds.social.search.service.SearchMatchService} does. Each line
   * is stripped, kept once, cut at {@value #MAX_HINT_LENGTH} characters, and
   * at most {@value #MAX_HINTS} lines are kept; a blank line is dropped. A
   * contributor that throws is logged and skipped.
   *
   * @param objectType the object's type, as the host names it
   * @param objectId the object's id
   * @param viewer the identity of the user the object is shown to
   * @param locale the viewer's locale
   * @return the hint lines, empty when there is none, never null
   */
  public List<String> getHints(String objectType, String objectId, Identity viewer, Locale locale) {
    if (StringUtils.isBlank(objectType) || StringUtils.isBlank(objectId) || viewer == null) {
      return List.of();
    }
    List<ObjectHintPlugin> contributors = getContributors(objectType);
    if (contributors.isEmpty()) {
      return List.of();
    }
    LinkedHashSet<String> hints = new LinkedHashSet<>();
    for (ObjectHintPlugin contributor : contributors) {
      for (String hint : getHints(contributor, objectId, viewer, locale)) {
        if (hints.size() >= MAX_HINTS) {
          return List.copyOf(hints);
        }
        if (StringUtils.isNotBlank(hint)) {
          hints.add(StringUtils.truncate(hint.strip(), MAX_HINT_LENGTH));
        }
      }
    }
    return List.copyOf(hints);
  }

  /**
   * The contributors of an object type, looked up by type in the current
   * container (an add-on's Spring {@code @Service} is registered there by the
   * Kernel-Spring bridge) and sorted by their implementation class name. A
   * contributor that cannot be instantiated, or whose type cannot be read, is
   * logged and left out.
   *
   * @param objectType the type the contributors must declare
   * @return the contributors, sorted, empty when none
   */
  List<ObjectHintPlugin> getContributors(String objectType) {
    ExoContainer container = ExoContainerContext.getCurrentContainerIfPresent();
    if (container == null) {
      return List.of();
    }
    List<ComponentAdapter<ObjectHintPlugin>> adapters = container.getComponentAdaptersOfType(ObjectHintPlugin.class);
    if (adapters == null || adapters.isEmpty()) {
      return List.of();
    }
    return adapters.stream()
                   .filter(Objects::nonNull)
                   .sorted(Comparator.comparing(ObjectHintService::getContributorName))
                   .map(this::getContributorInstance)
                   .filter(Objects::nonNull)
                   .filter(contributor -> hasObjectType(contributor, objectType))
                   .toList();
  }

  /**
   * The name a contributor is ordered by: the fully qualified name of its
   * adapter's implementation class, or else its component key.
   *
   * @param adapter the contributor's adapter in the container
   * @return the name, never null
   */
  static String getContributorName(ComponentAdapter<?> adapter) {
    Class<?> implementation = adapter.getComponentImplementation();
    if (implementation != null) {
      return implementation.getName();
    }
    Object key = adapter.getComponentKey();
    return key instanceof Class<?> keyClass ? keyClass.getName() : String.valueOf(key);
  }

  /**
   * The contributor an adapter holds, or null when it cannot be instantiated.
   *
   * @param adapter the contributor's adapter in the container
   * @return the contributor, or null
   */
  private ObjectHintPlugin getContributorInstance(ComponentAdapter<ObjectHintPlugin> adapter) {
    try {
      Object instance = adapter.getComponentInstance();
      return instance instanceof ObjectHintPlugin contributor ? contributor : null;
    } catch (RuntimeException e) {
      LOG.warn("Hint contributor {} could not be instantiated, the object is shown without its hints: {}",
               getContributorName(adapter),
               e.getMessage());
      return null;
    }
  }

  /**
   * Whether a contributor declares an object type; a contributor that throws
   * is logged and answers false.
   *
   * @param contributor the contributor
   * @param objectType the object's type
   * @return true when the contributor gives hints about that type
   */
  private boolean hasObjectType(ObjectHintPlugin contributor, String objectType) {
    try {
      return StringUtils.equals(objectType, contributor.getObjectType());
    } catch (RuntimeException e) {
      LOG.warn("Hint contributor {} gave no object type, the object is shown without its hints: {}",
               contributor.getClass().getName(),
               e.getMessage());
      return false;
    }
  }

  /**
   * One contributor's hints; a contributor that throws or answers null gives
   * none, and the throw is logged.
   *
   * @param contributor the contributor
   * @param objectId the object's id
   * @param viewer the viewer's identity
   * @param locale the viewer's locale
   * @return the contributor's lines, never null
   */
  private List<String> getHints(ObjectHintPlugin contributor, String objectId, Identity viewer, Locale locale) {
    try {
      List<String> hints = contributor.getHints(objectId, viewer, locale);
      return hints == null ? List.of() : new ArrayList<>(hints);
    } catch (RuntimeException e) {
      LOG.warn("Hint contributor {} failed, the object is shown without its hints: {}",
               contributor.getClass().getName(),
               e.getMessage());
      return List.of();
    }
  }

}
