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
package io.meeds.social.space.security.plugin;

import org.exoplatform.social.core.activity.model.ExoSocialActivity;
import org.exoplatform.social.core.identity.model.Identity;

import io.meeds.social.space.security.exception.ActivityAttachmentRefusedException;

/**
 * Contributed by the addon that stores the documents an activity names, to
 * refuse an activity or a comment that would carry a document of a space
 * keeping its documents inside into another stream. Asked before the activity
 * or the comment is stored, when it is created, updated or shared.
 * Implementations are collected at call time among the beans of every addon,
 * so an implementation carries {@code @Service}, is not final and has a bean
 * name of its own.
 */
public interface ActivityDocumentsGuardPlugin {

  /**
   * Decides the documents the call gives the activity or the comment: its files
   * and the document parameters of its template. What the stored version, or
   * the activity a share copies, already carried is not decided again.
   *
   * @param streamOwner the owner of the stream the activity is posted in, a
   *          space or a user; for a comment, the stream of its activity
   * @param activity the activity or the comment about to be stored
   * @param storedActivity the stored version of the activity or the comment on
   *          an update; on a share, the activity shared; null on a creation
   * @throws ActivityAttachmentRefusedException when it would carry a document
   *           of a space keeping its documents inside into a stream other
   *           than that space's
   */
  void checkActivityDocuments(Identity streamOwner,
                              ExoSocialActivity activity,
                              ExoSocialActivity storedActivity) throws ActivityAttachmentRefusedException;

}
