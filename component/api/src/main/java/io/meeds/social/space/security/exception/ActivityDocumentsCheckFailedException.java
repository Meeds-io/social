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
package io.meeds.social.space.security.exception;

/**
 * The documents an activity or a comment would carry could not be checked: an
 * {@link io.meeds.social.space.security.plugin.ActivityDocumentsGuardPlugin}
 * failed otherwise than by a refusal. The activity or the comment is not
 * stored: the check fails closed. Unchecked, like the refusal; a caller that
 * answers a user maps it to an error carrying {@link #getMessageCode()}.
 */
public class ActivityDocumentsCheckFailedException extends RuntimeException {

  /** The message code a caller answers, which names the failure */
  public static final String MESSAGE_CODE     = "activity.documents.checkFailed";

  private static final long  serialVersionUID = 6182047395513870236L;

  /**
   * @param cause the failure of the plugin
   */
  public ActivityDocumentsCheckFailedException(Throwable cause) {
    super("The documents of an activity could not be checked", cause);
  }

  /**
   * @return the message code a caller answers
   */
  public String getMessageCode() {
    return MESSAGE_CODE;
  }

}
