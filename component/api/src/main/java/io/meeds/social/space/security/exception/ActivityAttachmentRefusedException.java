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

import io.meeds.social.space.security.SpaceSecurityAudit;

/**
 * Refuses to attach a document of a space keeping its documents inside to
 * content that lies outside that space: an activity or a comment of another
 * stream, or an entity of another space. Unchecked, so that it leaves the
 * methods that save such content without changing their signature; a caller
 * that answers a user maps it ahead of its catch-all, answers the message code
 * and records the refusal with {@link #audit(String, String)}. Nobody is
 * exempt: the refusal does not depend on who attaches the document.
 */
public class ActivityAttachmentRefusedException extends IllegalArgumentException {

  /** The message code of the refusal, which the UI shows as a label */
  public static final String KEPT_INSIDE_ATTACH = "documents.space.keptInside.attach";

  /** The action recorded for a refused attachment */
  public static final String ATTACH_ACTION      = "attach";

  /** The channel recorded for a refusal answered on a REST endpoint */
  public static final String REST_CHANNEL       = "REST";

  /**
   * The channel recorded for a refusal answered to an MCP tool, by the add-ons
   * whose tools attach a document to an entity
   */
  public static final String MCP_CHANNEL        = "MCP";

  private static final long  serialVersionUID   = 4217360598734162081L;

  private final long         spaceId;

  private final String       documentId;

  private final String       action;

  /**
   * @param messageCode the message code the caller answers
   * @param spaceId the space keeping its documents inside that holds the
   *          document
   * @param documentId the refused document's identifier, never its name
   * @param action the refused action, recorded with the refusal
   */
  public ActivityAttachmentRefusedException(String messageCode, long spaceId, String documentId, String action) {
    super(messageCode);
    this.spaceId = spaceId;
    this.documentId = documentId;
    this.action = action;
  }

  /**
   * @return the message code the caller answers
   */
  public String getMessageCode() {
    return getMessage();
  }

  public long getSpaceId() {
    return spaceId;
  }

  public String getDocumentId() {
    return documentId;
  }

  public String getAction() {
    return action;
  }

  /**
   * Records the refusal as {@code ACTION_REFUSED}.
   *
   * @param actor the user whose request was refused
   * @param channel the channel the request came through
   */
  public void audit(String actor, String channel) {
    SpaceSecurityAudit.actionRefused(spaceId, documentId, action, actor, channel);
  }

}
