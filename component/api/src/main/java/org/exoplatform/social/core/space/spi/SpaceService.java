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
package org.exoplatform.social.core.space.spi;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.meeds.social.space.constant.UserSpacesScope;
import io.meeds.social.space.invitation.model.SpaceInvitationLink;
import io.meeds.social.space.model.SpaceCreationInstance;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.utils.ListAccess;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.model.SpaceExternalInvitation;
import org.exoplatform.social.core.space.SpaceException;
import org.exoplatform.social.core.space.SpaceFilter;
import org.exoplatform.social.core.space.SpaceListenerPlugin;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.web.security.security.TokenServiceInitializationException;

/**
 * Provides methods to work with Space.
 *
 * @since Aug 29, 2008
 */
public interface SpaceService {

  /**
   * The requested parent that detaches a space from its parent: a value the
   * REST binder never produces from a null or unparsable payload.
   */
  long DETACH_PARENT_SPACE_ID = -1L;


  /**
   * Gets a space by its pretty name.
   *
   * @param spacePrettyName The space's pretty name.
   * @return The space.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default Space getSpaceByPrettyName(String spacePrettyName) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a space by its group Id.
   *
   * @param groupId The group Id.
   * @return The space.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default Space getSpaceByGroupId(String groupId) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets the group ids of the spaces whose display name contains a text,
   * ignoring case, with no permission check: the result names hidden spaces
   * too, and the caller filters what it shows.
   *
   * @param text a text the display name must contain
   * @param limit the most group ids read, of the spaces in creation order
   * @return the group ids, none for a blank text
   */
  default List<String> getSpaceGroupIdsByDisplayName(String text, int limit) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a space by its Id.
   *
   * @param spaceId Id of the space.
   * @return The space.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default Space getSpaceById(String spaceId) {
    try {
      return getSpaceById(Long.parseLong(spaceId));
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /**
   * Gets a space by its Id.
   *
   * @param spaceId Id of the space.
   * @return The space.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default Space getSpaceById(long spaceId) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access that contains all spaces.
   *
   * @return The list access.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default ListAccess<Space> getAllSpacesWithListAccess() {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access that contains all spaces matching with a filter.
   *
   * @param spaceFilter The space filter.
   * @return The list access.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default ListAccess<Space> getAllSpacesByFilter(SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user has the "manager"
   * role.
   *
   * @param username The remote user Id.
   * @return The list access.
   * @LevelAPI Platform
   */
  default ListAccess<Space> getManagerSpaces(String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user has the "manager"
   * role. This list access matches with the provided space filter.
   *
   * @param username The remote user Id.
   * @param spaceFilter The space filter.
   * @return The list access.
   * @LevelAPI Platform
   */
  default ListAccess<Space> getManagerSpacesByFilter(String username, SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user has the "manager" role
   * or is identified as "admin" in the associated Space template.
   *
   * @param username The remote user Id.
   * @param spaceFilter The space filter.
   * @return The list access.
   */
  default ListAccess<Space> getEditableSpacesByFilter(String username, SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user has the "member" role.
   *
   * @param username The remote user Id.
   * @return The list access.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default ListAccess<Space> getMemberSpaces(String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user has the "member" role.
   * This list access matches with the provided space filter.
   *
   * @param username The remote user Id.
   * @param spaceFilter The space filter.
   * @return The list access.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default ListAccess<Space> getMemberSpacesByFilter(String username, SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list of favorite spaces of a user. This list access matches with the
   * provided space filter.
   *
   * @param username The remote Id of user
   * @param spaceFilter {@link SpaceFilter} used to filter on spaces
   * @return {@link ListAccess} of {@link Space} marked as favorite of user
   * @since Meeds 1.4.0
   */
  default ListAccess<Space> getFavoriteSpacesByFilter(String username, SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user has the "member" role
   * or is identified as "admin" in the associated Space template.
   *
   * @param username The remote user Id.
   * @return The space list access.
   */
  default ListAccess<Space> getAccessibleSpacesWithListAccess(String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user has the "member" role
   * or is identified as "admin" in the associated Space template.
   *
   * @param username The remote user Id.
   * @param spaceFilter The provided space filter.
   * @return The list access.
   */
  default ListAccess<Space> getAccessibleSpacesByFilter(String username, SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user is invited to join.
   *
   * @param username The remote user Id.
   * @return The list access.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default ListAccess<Space> getInvitedSpacesWithListAccess(String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user is invited to join.
   * This list access matches with the provided space filter.
   *
   * @param username The remote user Id.
   * @param spaceFilter The provided space filter.
   * @return The list access.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default ListAccess<Space> getInvitedSpacesByFilter(String username, SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user sent a request for
   * joining a space.
   *
   * @param username The remote user Id.
   * @return The list access.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default ListAccess<Space> getPendingSpacesWithListAccess(String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all spaces that a user sent a request for
   * joining a space. This list access matches with the provided space filter.
   *
   * @param username The remote user Id.
   * @param spaceFilter The provided space filter.
   * @return The list access.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default ListAccess<Space> getPendingSpacesByFilter(String username, SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Creates a new space: creating a group, its group navigation with pages
   *
   * @param space The space to be created.
   * @param creatorUsername The remote user Id.
   * @return The created space.
   * @LevelAPI Platform
   */
  default Space createSpace(Space space, String creatorUsername) {
    throw new UnsupportedOperationException();
  }

  /**
   * Updates information of a space and invites all users from
   * identitiesToInvite to join this space. The space keeps its stored parent. Its member,
   * manager, redactor, publisher, invited and pending arrays are not saved:
   * memberships change through {@link #addMember}, {@link #removeMember},
   * {@link #setManager}, {@link #addRedactor}, {@link #removeRedactor},
   * {@link #addPublisher}, {@link #removePublisher}, {@link #addInvitedUser},
   * {@link #removeInvitedUser}, {@link #addPendingUser},
   * {@link #removePendingUser} and {@link #setIgnored}.
   *
   * @param existingSpace The existing space to be updated.
   * @param identitiesToInvite The list of identities who are invited to join
   *          the space. Identity could be of type user or space
   * @return updated space entity
   * @deprecated use {@link #updateSpace(Space, Long, List, String)}, which
   *             changes the parent on behalf of a user; not for removal
   */
  @Deprecated(since = "7.3.0", forRemoval = false)
  default Space updateSpace(Space existingSpace, List<Identity> identitiesToInvite) {
    throw new UnsupportedOperationException();
  }

  /**
   * Updates information of a space on behalf of a user, invites all users from
   * identitiesToInvite to join this space, and changes its parent when one is
   * requested. The parent is decided on the stored one, never on the parent the
   * given space carries. Its member,
   * manager, redactor, publisher, invited and pending arrays are not saved:
   * memberships change through {@link #addMember}, {@link #removeMember},
   * {@link #setManager}, {@link #addRedactor}, {@link #removeRedactor},
   * {@link #addPublisher}, {@link #removePublisher}, {@link #addInvitedUser},
   * {@link #removeInvitedUser}, {@link #addPendingUser},
   * {@link #removePendingUser} and {@link #setIgnored}.
   *
   * @param existingSpace The existing space to be updated.
   * @param requestedParentSpaceId null or 0 to keep the stored parent,
   *          {@link #DETACH_PARENT_SPACE_ID} to detach the space from it, or
   *          the id of the new parent
   * @param identitiesToInvite The list of identities who are invited to join
   *          the space. Identity could be of type user or space
   * @param username the user changing the space
   * @return updated space entity
   * @throws SpaceException {@link SpaceException.Code#SUBSPACES_PERMISSIONS}
   *           when the user is neither a member nor a super manager of the new
   *           parent; {@link SpaceException.Code#SPACE_PERMISSION} or
   *           {@link SpaceException.Code#SUBSPACES_LIMIT_REACHED} when the
   *           parent's template refuses it;
   *           {@link SpaceException.Code#SUBSPACES_INVALID_PARENT} when the
   *           new parent is the space itself or one of its descendants;
   *           {@link SpaceException.Code#SUBSPACES_PARENT_REQUIRED} when the
   *           space's template is a sub-space template and the space is
   *           detached
   */
  default Space updateSpace(Space existingSpace,
                            Long requestedParentSpaceId,
                            List<Identity> identitiesToInvite,
                            String username) throws SpaceException {
    throw new UnsupportedOperationException();
  }

  /**
   * Decides, writing nothing, the parent change
   * {@link #updateSpace(Space, Long, List, String)} would make with the same
   * arguments, so that a caller refuses it before it writes anything else of a
   * request; the update decides it again when it saves.
   *
   * @param existingSpace The existing space to be updated.
   * @param requestedParentSpaceId as for
   *          {@link #updateSpace(Space, Long, List, String)}
   * @param username the user changing the space
   * @throws SpaceException as {@link #updateSpace(Space, Long, List, String)}
   *           refuses the parent
   */
  default void checkSpaceParentChange(Space existingSpace,
                                      Long requestedParentSpaceId,
                                      String username) throws SpaceException {
    throw new UnsupportedOperationException();
  }

  /**
   * Updates information of a space. The space keeps its stored parent. Its member,
   * manager, redactor, publisher, invited and pending arrays are not saved:
   * memberships change through {@link #addMember}, {@link #removeMember},
   * {@link #setManager}, {@link #addRedactor}, {@link #removeRedactor},
   * {@link #addPublisher}, {@link #removePublisher}, {@link #addInvitedUser},
   * {@link #removeInvitedUser}, {@link #addPendingUser},
   * {@link #removePendingUser} and {@link #setIgnored}.
   *
   * @param existingSpace The existing space to be updated.
   * @return The updated space.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   * @deprecated use {@link #updateSpace(Space, Long, List, String)}, which
   *             changes the parent on behalf of a user; not for removal
   */
  @Deprecated(since = "7.3.0", forRemoval = false)
  default Space updateSpace(Space existingSpace) {
    throw new UnsupportedOperationException();
  }

  /**
   * Updates a space's avatar.
   *
   * @param existingSpace The existing space to be updated.
   * @param username user making the modification
   * @return The updated space.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default Space updateSpaceAvatar(Space existingSpace, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Updates a space's avatar.
   *
   * @param existingSpace The existing space to be updated.
   * @param username user making the modification
   * @return The updated space.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default Space updateSpaceBanner(Space existingSpace, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Deletes a space. When a space is deleted, all of its page navigations and
   * its group will be deleted.
   *
   * @param space The space to be deleted.
   * @throws SpaceException when the space can't be deleted
   */
  default void deleteSpace(Space space) throws SpaceException {
    throw new UnsupportedOperationException();
  }

  /**
   * Deletes a space without deleting the user's group. When a space is deleted,
   * all of its page navigations and its group will be deleted.
   *
   * @param space The space to be deleted.
   * @throws SpaceException when the space can't be deleted
   */
  default void deleteSpace(Space space, boolean deleteGroup) throws SpaceException {
  }

  /**
   * Adds a user to the list of pending requests for joining a space.
   *
   * @param space The exising space.
   * @param username The remote user Id.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default void addPendingUser(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Removes a user from a list of pending requests for joining a space.
   *
   * @param space The existing space.
   * @param username The remote user Id.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default void removePendingUser(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if a user is in the list of pending requests for joining a space.
   *
   * @param space The existing space.
   * @param username The remote user Id.
   * @return TRUE if the user request is pending. Otherwise, it is FALSE.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default boolean isPendingUser(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Adds a user to the list of users who are invited to join a space.
   *
   * @param space The existing space.
   * @param username The remote user Id.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default void addInvitedUser(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Removes a user from the list of users who are invited to join a space.
   *
   * @param space The existing space.
   * @param username The remote user Id.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default void removeInvitedUser(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if a user is in the list of users who are invited to join a space.
   *
   * @param space The existing space.
   * @param username The remote user Id.
   * @return TRUE if the user is in the list of invited users. Otherwise, it is
   *         FALSE.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default boolean isInvitedUser(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Adds a user to a space. The user will get the "member" role in a space.
   *
   * @param space The existing space.
   * @param username The remote user Id.
   * @LevelAPI Platform
   */
  default void addMember(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Removes a member from a space.
   *
   * @param space The existing space.
   * @param username The remote user Id.
   * @LevelAPI Platform
   */
  default void removeMember(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if a given user is member of space or not.
   *
   * @param space The existing space.
   * @param username The remote user Id.
   * @return TRUE if the user is member. Otherwise, it is FALSE.
   * @LevelAPI Platform
   */
  default boolean isMember(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Assigns the "redactor" role to a user in a space.
   *
   * @param space The space that its user is assigned to redactor.
   * @param username The remote user Id.
   * @LevelAPI Platform
   */
  default void addRedactor(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Removes the "redactor" role of a user in a space.
   *
   * @param space The space that its user is assigned to redactor.
   * @param username The remote user Id.
   * @LevelAPI Platform
   */
  default void removeRedactor(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if a given user has the "redactor" role in a space.
   *
   * @param space The space that its user is checked if he has the "redactor"
   *          role or not.
   * @param username The remote user Id.
   * @return "True" if the user has the "redactor" role. Otherwise, it returns
   *         "false".
   * @LevelAPI Platform
   */
  default boolean isRedactor(Space space, String username) {
    return false;
  }

  /**
   * Assigns the "publisher" role to a user in a space.
   *
   * @param space The space that its user is assigned to publisher.
   * @param username The remote user Id.
   * @LevelAPI Platform
   */
  default void addPublisher(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Removes the "publisher" role of a user in a space.
   *
   * @param space The space that its user is assigned to publisher.
   * @param username The remote user Id.
   * @LevelAPI Platform
   */
  default void removePublisher(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if a given user has the "publisher" role in a space.
   *
   * @param space The space that its user is checked if he has the "publisher"
   *          role or not.
   * @param username The remote user Id.
   * @return "True" if the user has the "publisher" role. Otherwise, it returns
   *         "false".
   * @LevelAPI Platform
   */
  default boolean isPublisher(Space space, String username) {
    return false;
  }

  /**
   * Checks if a given space has at least one "redactor"
   *
   * @param space The space that its user is checked if he has the "redactor"
   *          role or not.
   * @return true if the user has a "redactor" role into it
   */
  default boolean hasRedactor(Space space) {
    return false;
  }

  /**
   * checks whether the user can add content on space or not
   * 
   * @param space {@link Space}
   * @param viewer {@link org.exoplatform.services.security.Identity}
   * @return true if can add content, else false
   */
  default boolean canRedactOnSpace(Space space, org.exoplatform.services.security.Identity viewer) {
    return viewer != null && canRedactOnSpace(space, viewer.getUserId());
  }

  /**
   * checks whether the user can add content on space or not
   * 
   * @param space {@link Space}
   * @param username
   * @return true if can add content, else false
   */
  default boolean canRedactOnSpace(Space space, String username) {
    if (username == null) {
      return false;
    } else if (isMember(space, username)
               && (!hasRedactor(space)
                   || isRedactor(space, username)
                   || isManager(space, username)
                   || isPublisher(space, username))
               ) {
      return true;
    } else {
      return isSuperManager(space, username);
    }
  }

  /**
   * checks whether the user can publish content in a space or not
   * 
   * @param space {@link Space}
   * @param username
   * @return true if can publish content, else false
   */
  default boolean canPublishOnSpace(Space space, String username) {
    if (username == null) {
      return false;
    } else if (isMember(space, username)
               && (isPublisher(space, username) || isManager(space, username))) {
      return true;
    } else {
      return isSuperManager(space, username) || isContentPublisher(username);
    }
  }

  /**
   * checks whether the user can manage the space or not
   * 
   * @param space {@link Space}
   * @param username
   * @return true if can manage the space, else false
   */
  default boolean canManageSpace(Space space, String username) {
    if (username == null || space == null) {
      return false;
    } else if (isMember(space, username) && isManager(space, username)) {
      return true;
    } else {
      return isSuperManager(space, username);
    }
  }

  /**
   * @param space {@link Space} to check
   * @param username user name
   * @return true if can create public site else false
   */
  default boolean canManageSpacePublicSite(Space space, String username) {
    return false;
  }

  /**
   * @param space {@link Space} to check
   * @param username user name
   * @return true if can manage site layout else false
   */
  default boolean canManageSpaceLayout(Space space, String username) {
    return false;
  }

  /**
   * Checks the deletion permissions added from SpaceTemplate entity to Space
   * entity in space creation step. If empty, then space admin can delete the
   * space
   * 
   * @param space {@link Space}
   * @param username
   * @return true if can delete the space, else false
   */
  default boolean canDeleteSpace(Space space, String username) {
    return canManageSpace(space, username);
  }

  /**
   * checks whether the user can view the space or not
   * 
   * @param space {@link Space}
   * @param username
   * @return true if can view the space, else false
   */
  default boolean canViewSpace(Space space, String username) {
    if (username == null) {
      return false;
    } else if (isMember(space, username)) {
      return true;
    } else {
      return isSuperManager(space, username);
    }
  }

  /**
   * checks whether the user can list the space or not
   *
   * @param space {@link Space}
   * @param username
   * @return true if can list the space, else false
   */
  default boolean canListSpace(Space space, String username) {
    return space != null
        && (!Space.HIDDEN.equals(space.getVisibility()) || canViewSpace(space, username) || isInvitedUser(space, username));
  }

  /**
   * Checks whether the user can access Space Public Site or not
   * 
   * @param space {@link Space}
   * @param username User name identifier
   * @return true if can access sitch Space Settings else false
   */
  default boolean canAccessSpacePublicSite(Space space, String username) {
    return false;
  }

  /**
   * Assigns the "manager" role to a user in a space.
   *
   * @param space The space that its user is assigned to manager.
   * @param username The remote user Id.
   * @param isManager "True" if the user gets the "manager" role. "False" if the
   *          user only gets the "member" role.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default void setManager(Space space, String username, boolean isManager) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if a given user has the "manager" role in a space.
   *
   * @param space The space that its user is checked if he has the "manager"
   *          role or not.
   * @param username The remote user Id.
   * @return "True" if the user has the "manager" role. Otherwise, it returns
   *         "false".
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default boolean isManager(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if a given user is the only one who has the "manager" role in a
   * space.
   *
   * @param space The space that its user is checked if he is the only manager
   *          or not.
   * @param username The remote user Id.
   * @return "True" if the user Id is the only one who has "manager" role in the
   *         space. Otherwise, it returns "false".
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default boolean isOnlyManager(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if a given user can access a space or not.
   *
   * @param space The space that its user is checked if he can access it.
   * @param username The remote user Id.
   * @return "True" if the access permission is allowed. Otherwise, it returns
   *         "false".
   */
  default boolean hasAccessPermission(Space space, String username) {
    return canViewSpace(space, username);
  }

  /**
   * Checks if a given user has the setting permission to a space or not.
   *
   * @param space The space that its user is checked if he has the setting
   *          permission or not.
   * @param username The remote user Id.
   * @return If the user is root or the space's member, "true" is returned.
   *         Otherwise, it returns "false".
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default boolean hasSettingPermission(Space space, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Registers a space listener plugin to listen to space lifecyle events
   *
   * @param spaceListenerPlugin The space listener plugin to be registered.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default void registerSpaceListenerPlugin(SpaceListenerPlugin spaceListenerPlugin) {
    throw new UnsupportedOperationException();
  }

  /**
   * Unregisters an existing space listener plugin.
   *
   * @param spaceListenerPlugin The space listener plugin to be unregistered.
   * @LevelAPI Platform
   * @since 1.2.0-GA
   */
  default void unregisterSpaceListenerPlugin(SpaceListenerPlugin spaceListenerPlugin) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets spaces that a given user can see.
   * 
   * @param username Id of the user.
   * @param spaceFilter The condition by which spaces are filtered.
   * @return The list of spaces.
   * @LevelAPI Platform
   * @since 1.2.5-GA
   */
  default ListAccess<Space> getVisibleSpacesWithListAccess(String username, SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Creates a new space and invites all users from identitiesToInvite to join
   * this newly created space.
   *
   * @param space The space to be created.
   * @param creator The user who creates the space.
   * @param identitiesToInvite The list of identities who are invited to join
   *          the space. Identity could be of type user or space
   * @return The space.
   * @throws SpaceException with possible code
   *           SpaceException.Code.SPACE_ALREADY_EXIST; UNABLE_TO_ADD_CREATOR
   */
  default Space createSpace(Space space, String creator, List<Identity> identitiesToInvite) throws SpaceException {
    throw new UnsupportedOperationException();
  }

  /**
   * Creates a new space and invites all users from identitiesToInvite to join
   * this newly created space.
   *
   * @param space The space to be created.
   * @param creator The user who creates the space.
   * @param identitiesToInvite The list of identities who are invited to join the
   *          space. Identity could be of type user or space
   * @param parentSpaceId The target parent space id
   * @return The space.
   * @throws SpaceException with possible code
   *           SpaceException.Code.SPACE_ALREADY_EXIST; UNABLE_TO_ADD_CREATOR
   */
  default Space createSpace(Space space,
                            String creator,
                            List<Identity> identitiesToInvite,
                            long parentSpaceId) throws SpaceException {
    throw new UnsupportedOperationException();
  }

  /**
   * Saves a new space or updates a space.
   *
   * @param space The space to be saved or updated.
   */
  default Space createSpace(Space space) {
    throw new UnsupportedOperationException();
  }

  /**
   * Renames a space.
   *
   * @param space The space to be renamed.
   * @param newDisplayName New name of the space.
   */
  default void renameSpace(Space space, String newDisplayName) {
    throw new UnsupportedOperationException();
  }

  /**
   * Renames a space by an identity who has rights of super admin.
   *
   * @param username The identity who has renamed a space.
   * @param space The space to be renamed.
   * @param newDisplayName New name of the space.
   * @throws SpaceException
   * @LevelAPI Platform
   * @since 4.0.0
   */
  default void renameSpace(Space space, String newDisplayName, String username) throws SpaceException {
    throw new UnsupportedOperationException();
  }

  /**
   * Deletes a space by its Id.
   *
   * @param spaceId Id of the deleted space.
   * @throws SpaceException
   */
  default void deleteSpace(String spaceId) throws SpaceException {
    deleteSpace(getSpaceById(spaceId));
  }

  /**
   * Adds a user to space as "member".
   *
   * @param spaceId Id of the space.
   * @param username Id of the user (remoteId).
   */
  default void addMember(String spaceId, String username) {
    addMember(getSpaceById(spaceId), username);
  }

  /**
   * Removes a member from space.
   *
   * @param spaceId Id of the space.
   * @param username Id of the user (remoteId).
   */
  default void removeMember(String spaceId, String username) {
    removeMember(getSpaceById(spaceId), username);
  }

  /**
   * Checks if a given user is space member or not.
   *
   * @param spaceId Id of the space.
   * @param username Id of user (remoteId).
   * @return "True" if the user is space member. Otherwise, it returns "false".
   */
  default boolean isMember(String spaceId, String username) {
    return isMember(getSpaceById(spaceId), username);
  }

  /**
   * Checks if a user is in the list of users who have ignored the space.
   *
   * @param space The existing space.
   * @param username The remote user Id.
   * @return TRUE if the space is an ignored space. Otherwise, it is FALSE.
   */
  default boolean isIgnored(Space space, String username) {
    return false;
  }

  /**
   * Assigns the user who has ignored the space.
   *
   * @param spaceId The Id of the space ignored by the user.
   * @param username The remote user Id.
   */
  default void setIgnored(String spaceId, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Updates the most recently accessed space of a user to the top of spaces
   * list.
   *
   * @param remoteId The remote Id of the user.
   * @param space The last accessed space of the user.
   */
  default void updateSpaceAccessed(String remoteId, Space space) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets the last spaces that have been created.
   *
   * @param limit the limit of spaces to provide.
   * @return The last spaces.
   * @LevelAPI Experimental
   * @since 4.0.x
   */
  default List<Space> getLastSpaces(int limit) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list of the most recently accessed spaces of a user.
   *
   * @param remoteId The remote Id of a user.
   * @LevelAPI Platform
   */
  default ListAccess<Space> getLastAccessedSpace(String remoteId) {
    throw new UnsupportedOperationException();
  }

  /**
   * @param username
   * @param spaceFilter
   * @return
   */
  default ListAccess<Space> getLastAccessedSpaceByFilter(String username, SpaceFilter spaceFilter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Registers a space lifecycle listener.
   *
   * @param listener The space lifecycle listener to be registered.
   */
  default void registerSpaceLifeCycleListener(SpaceLifeCycleListener listener) {
    throw new UnsupportedOperationException();
  }

  /**
   * Unregisters a space lifecycle listener.
   *
   * @param listener The space lifecycle listener to be unregistered.
   */
  default void unregisterSpaceLifeCycleListener(SpaceLifeCycleListener listener) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets the list of spaces which are visited by users
   *
   * @param remoteId
   * @return
   */
  default ListAccess<Space> getVisitedSpaces(String remoteId) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if the user is a super manager of all spaces
   *
   * @param username user name
   * @return true if the user is member of super administrators groups, else
   *         false
   */
  default boolean isSuperManager(String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if the user is a super manager of designated space or not
   *
   * @param spaceId used {@link Space} identifier to check permissions
   * @param username user name
   * @return true if the user is a super manager, else false
   */
  default boolean isSuperManager(long spaceId, String username) {
    return isSuperManager(getSpaceById(spaceId), username);
  }

  /**
   * Checks if the user is a super manager of designated space or not
   *
   * @param space used {@link Space} to check permissions
   * @param username user name
   * @return true if the user is a super manager, else false
   */
  default boolean isSuperManager(Space space, String username) {
    return isSuperManager(username);
  }

  /**
   * Checks if the user is a content manager of all spaces
   *
   * @param username user name
   * @return true if the user is a content manager
   */
  default boolean isContentManager(String username) {
    return isSuperManager(username);
  }

  /**
   * Checks if the user is a content publisher of all spaces
   *
   * @param username user name
   * @return true if the user is a content publisher
   */
  default boolean isContentPublisher(String username) {
    return isSuperManager(username);
  }

  /**
   * Invites users or members of spaces identified by identities list into a a
   * designated space
   * 
   * @param space target {@link Space} to invite identites
   * @param identitiesToInvite {@link List} of {@link Identity} (space or user)
   *          to invite
   */
  default void inviteIdentities(Space space, List<Identity> identitiesToInvite) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks if a specific space contains external users
   *
   * @param spaceId
   * @return true if the space contains external users
   */
  default boolean isSpaceContainsExternals(Long spaceId) {
    throw new UnsupportedOperationException();
  }

  /**
   * Retrieves the list of pending 'requests to join' a space that the user
   * manages
   * 
   * @param remoteId
   * @return {@link ListAccess} of {@link Space} with pending users requesting
   *         to join spaces that the designated user manages
   */
  default ListAccess<Space> getPendingSpaceRequestsToManage(String remoteId) {
    throw new UnsupportedOperationException();
  }

  /**
   * @return a list of external invitations in space
   */
  default List<SpaceExternalInvitation> findSpaceExternalInvitationsBySpaceId(String spaceId) {
    throw new UnsupportedOperationException();
  }

  /**
   * Add an external invitation to space
   *
   * @param spaceId
   * @param email
   * @param tokenId
   */
  default void saveSpaceExternalInvitation(String spaceId, String email, String tokenId) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a Space external invitation by its Id.
   *
   * @param invitationId
   */
  default SpaceExternalInvitation getSpaceExternalInvitationById(String invitationId) {
    throw new UnsupportedOperationException();
  }

  /**
   * delete an external invitation from a space
   *
   * @param invitationId
   */
  default void deleteSpaceExternalInvitation(String invitationId) {
    throw new UnsupportedOperationException();
  }

  /**
   * @param email
   * @return a list of spaces ids by external email
   */
  default List<String> findExternalInvitationsSpacesByEmail(String email) {
    throw new UnsupportedOperationException();
  }

  /**
   * delete external invitations
   *
   * @param email
   */
  default void deleteExternalUserInvitations(String email) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a list access containing all common spaces between two users
   *
   * @param username current user id
   * @param otherUsername visited profile user id
   * @return list of common spaces between two users in param
   */
  default ListAccess<Space> getCommonSpaces(String username, String otherUsername) {
    throw new UnsupportedOperationException();
  }

  /**
   * Lists the spaces of a profile owner, as they are visible to a given viewer.
   * <p>
   * This method is the single decision point of the profile spaces listing: it
   * resolves the viewer's type, decides the effective scope and applies the
   * visibility filter. The four cases it implements are:
   * <ol>
   * <li>internal viewer on their own profile: all their spaces, hidden ones
   * included;</li>
   * <li>internal viewer on an internal owner's profile: the owner's spaces,
   * minus the hidden spaces the viewer is not a member of;</li>
   * <li>internal viewer on an external owner's profile: common spaces only;</li>
   * <li>external viewer, whoever the owner is: common spaces only, the
   * requested scope being overridden.</li>
   * </ol>
   * Only the member role is taken into account: invitations and join requests
   * are excluded. A PRIVATE space the viewer is not a member of is listed; only
   * HIDDEN spaces are filtered out. Sub spaces are listed flat, alongside their
   * parent.
   *
   * @param viewerUsername The remote user Id of the user viewing the profile
   * @param profileOwnerUsername The remote user Id of the profile owner
   * @param scope The requested {@link UserSpacesScope}. Narrowed by this method
   *          when the viewer may not use it; never a cause of denial
   * @param offset The starting point
   * @param limit The maximum number of returned results
   * @return {@link List} of {@link Space} visible to the viewer
   * @throws ObjectNotFoundException when the profile owner does not exist
   */
  default List<Space> getUserSpaces(String viewerUsername,
                                    String profileOwnerUsername,
                                    UserSpacesScope scope,
                                    long offset,
                                    long limit) throws ObjectNotFoundException {
    throw new UnsupportedOperationException();
  }

  /**
   * Counts the spaces of a profile owner, as they are visible to a given viewer,
   * applying the same rules as
   * {@link #getUserSpaces(String, String, UserSpacesScope, long, long)}.
   *
   * @param viewerUsername The remote user Id of the user viewing the profile
   * @param profileOwnerUsername The remote user Id of the profile owner
   * @param scope The requested {@link UserSpacesScope}
   * @return the number of spaces visible to the viewer
   * @throws ObjectNotFoundException when the profile owner does not exist
   */
  default int countUserSpaces(String viewerUsername,
                              String profileOwnerUsername,
                              UserSpacesScope scope) throws ObjectNotFoundException {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks that a viewer may ask for the spaces of a profile owner through the
   * legacy listing {@code GET /v1/social/users/{id}/spaces}, which is gated on
   * the relationship between the two users: the profile owner themselves, the
   * super user, or a user in a CONFIRMED relationship with the profile owner.
   * What the viewer then receives is decided by
   * {@link #getUserSpaces(String, String, UserSpacesScope, long, long)}.
   *
   * @param viewerUsername The remote user Id of the user asking for the listing
   * @param profileOwnerUsername The remote user Id of the profile owner
   * @throws ObjectNotFoundException when the profile owner does not exist
   * @throws IllegalAccessException when the viewer is neither the profile
   *           owner, nor the super user, nor a confirmed connection of the
   *           profile owner
   */
  default void checkUserSpacesAccess(String viewerUsername,
                                     String profileOwnerUsername) throws ObjectNotFoundException, IllegalAccessException {
    throw new UnsupportedOperationException();
  }

  /**
   * Gives the groups whose members a viewer's users lists are limited to: the
   * users directory, its online list, its export and its advanced search. A
   * guest, that is a member of the {@code /platform/externals} group who is not
   * an administrator, lists only the members of the spaces they are a member
   * of:
   * <ol>
   * <li>internal viewer, or administrator (an external one included):
   * {@code null}, the viewer is unrestricted and the requested spaces and
   * groups apply as they are;</li>
   * <li>guest who requests neither spaces nor groups: the groups of every
   * space they are a member of;</li>
   * <li>guest who requests spaces or groups: the groups of the spaces they are
   * a member of that the request names, by space technical identifier or by
   * group identifier. A space they are not a member of, and a group that is
   * not the group of one of their spaces, are dropped silently;</li>
   * <li>viewer whose identity cannot be resolved, an unknown or a deleted user
   * included: an empty list, since such a viewer must not be treated as an
   * internal one.</li>
   * </ol>
   * An empty list means that nothing is left to list: the caller returns an
   * empty result, never a search without group.
   *
   * @param viewerUsername The remote user Id of the user listing the users
   * @param spaceIds The requested spaces technical identifiers, may be null
   * @param groupIds The requested groups identifiers, may be null
   * @return {@code null} when the viewer is unrestricted, else the {@link List}
   *         of the groups identifiers the viewer's users lists are limited to,
   *         empty when nothing is left
   */
  default List<String> getUsersListGroupIds(String viewerUsername, List<Long> spaceIds, List<String> groupIds) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a {@link List} of Space technical identifiers where the user has the
   * "member" role.
   *
   * @param username The remote user Id.
   * @param offset The starting point
   * @param limit The limitation of returned results
   * @return {@link List} of Space technical identifiers
   */
  default List<String> getMemberSpacesIds(String username, int offset, int limit) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets a {@link List} of Space technical identifiers where the user has the
   * "manager" role.
   *
   * @param username The remote user Id.
   * @param offset The starting point
   * @param limit The limitation of returned results
   * @return {@link List} of Space technical identifiers
   */
  default List<String> getManagerSpacesIds(String username, int offset, int limit) {
    throw new UnsupportedOperationException();
  }

  /**
   * Count Spaces where the user has the "manager" role.
   *
   * @param username The remote user Id
   * @return @return the count of spaces
   */
  default int getManagerSpacesCount(String username) {
    throw new UnsupportedOperationException();
  }


  /**
   * Retrieves the Space Membership date
   * 
   * @param spaceId {@link Space} technical id
   * @param username User name (identifier)
   * @return {@link Instant} corresponding to the creation date of the
   *         membership
   */
  default Instant getSpaceMembershipDate(long spaceId, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Saves the space public site characteristics
   * 
   * @param spaceId
   * @param publicSiteVisibility Visibility of public site, possible values:
   *          manager, member, internal, authenticated or everyone.
   * @param username user identifier who's making the operation
   * @throws IllegalAccessException when
   * @throws ObjectNotFoundException
   */
  default void saveSpacePublicSite(String spaceId,
                                   String publicSiteVisibility,
                                   String username) throws ObjectNotFoundException, IllegalAccessException {
    throw new UnsupportedOperationException();
  }

  /**
   * Saves the space public site characteristics
   * 
   * @param space {@link Space}
   * @param publicSiteVisibility Visibility of public site, possible values:
   *          manager, member, internal, authenticated or everyone.
   */
  default void saveSpacePublicSite(Space space, String publicSiteVisibility) {
    throw new UnsupportedOperationException();
  }

  /**
   * @param space {@link Space}
   * @return Public site name if exists, else null
   */
  default String getSpacePublicSiteName(Space space) {
    throw new UnsupportedOperationException();
  }

  /**
   * @return the count of spaces by Space Template identifier
   */
  default Map<Long, Long> countSpacesByTemplate() {
    throw new UnsupportedOperationException();
  }

  /**
   * @return {@link List} of category identifiers associated to a set of space
   *         identifiers
   */
  default List<Long> getSpaceCategoryIds() {
    throw new UnsupportedOperationException();
  }

  /**
   * @param spaceCreationInstance
   * @return tokenId
   */
  default String prepareSpaceInstance(SpaceCreationInstance spaceCreationInstance) {
    throw new UnsupportedOperationException();
  }

  /**
   * Generates a signed invitation token for the given space and user identity.
   * <p>
   * The generated token typically embeds the required information
   * (e.g., space identifier and user identity identifier) and ensures
   * its integrity through a cryptographic signature mechanism.
   * </p>
   *
   * <p>
   * The returned token can be embedded in an invitation link and shared
   * with external users to grant them access to the specified space,
   * according to the underlying invitation policy.
   * </p>
   *
   * @param spaceId the unique identifier of the target space
   * @param userIdentityId the unique identifier of the user identity generating the invitation
   * @return a signed invitation token
   * @throws TokenServiceInitializationException if the token service cannot be initialized
   *         or if the token generation process fails
   */
  default String generateInvitationLink(Long spaceId, Long userIdentityId) throws Exception {
    throw new UnsupportedOperationException();
  }

  /**
   * Persists a space invitation for the given invitation token and target username.
   *
   * @param invitationToken the signed invitation token identifying the space and invitation context
   * @param username the username of the invited user
   * @throws ObjectNotFoundException if the space or user corresponding to the invitation cannot be found
   */
  default void saveSpaceInvitationLink(String invitationToken, String username) throws ObjectNotFoundException {
    throw new UnsupportedOperationException();
  }

  /**
   * Removes space invitation by given spaceID and invitedUserId after being joined a space
   *
   * @param spaceId target space id
   * @param username invited userId
   */
  default void removeSpaceInvitationLink(long spaceId, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Retrieves space invitation by given spaceId and invitedUserName and invitation type
   *
   * @param spaceId  target spaceId
   * @param username invited username
   * @return {@link SpaceInvitationLink}
   */
  default SpaceInvitationLink getSpaceInvitationLink(long spaceId, String username) {
    throw new UnsupportedOperationException();
  }

  /**
   * Triggers the event when a user joins a space via an invitation link.
   * <p>
   * Implementations of this method should notify all registered
   * {@link SpaceLifeCycleListener listeners}
   * that the user has joined the space through an invitation link.
   * </p>
   *
   * @param space     the {@link Space} that the user is joining
   * @param userId    the identifier of the user who joined the space
   * @param inviterId the identifier of the user who sent the invitation
   */
  default void triggerUserJoinedByInvitationLink(Space space, String userId, String inviterId) {
    throw new UnsupportedOperationException();
  }

  /**
   * Gets the sub-spaces of a parent space, as one viewer may see them, sorted
   * alphabetically.
   * <p>
   * HIDDEN sub-spaces are returned to their members <em>and</em> to users
   * invited to them &mdash; the platform-wide rule of
   * {@link #canListSpace(Space, String)} &mdash; unless {@code includeHidden}
   * is true, in which case every sub-space of the parent is returned whatever
   * the viewer's membership. That
   * flag lets a page expose hidden sub-spaces to non-members, so its only
   * legitimate source is a page setting written by a user who
   * {@link #canManageSpace(Space, String) can manage} the parent space; it
   * must never be taken from a client value.
   *
   * @param parentSpaceId the parent {@link Space} identifier
   * @param username the viewer's user name
   * @param includeHidden whether HIDDEN sub-spaces are returned whatever the
   *          viewer's membership in them
   * @param offset index of the first sub-space to return, zero based
   * @param limit maximum number of sub-spaces to return
   * @return the sub-spaces of the parent, sorted by title ascending, at most
   *         {@code limit} of them
   * @throws ObjectNotFoundException when no space has the given identifier
   * @throws IllegalAccessException when the viewer cannot view the parent
   *           space
   */
  default List<Space> getSubspaces(long parentSpaceId,
                                   String username,
                                   boolean includeHidden,
                                   long offset,
                                   long limit) throws ObjectNotFoundException, IllegalAccessException {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks whether a user may create a sub-space under a given parent space.
   * <p>
   * This is the creation-time rule enforced when a sub-space is actually
   * created, minus the per-template count that only a chosen template can be
   * checked against: the user is a member of the parent or a super manager, at
   * least one allowed sub-space template is usable by them, and the parent
   * template's global {@code subspacesMaxLimit} is not reached &mdash; counted
   * over every sub-space of the parent, hidden ones included. Creating a
   * sub-space may still be refused afterwards by the per-template limit.
   *
   * @param parentSpace the parent {@link Space}
   * @param username the user name to check
   * @param locale the {@link Locale} used to resolve the templates, may be null
   * @return true when the user may create a sub-space under that parent, else
   *         false
   */
  default boolean canCreateSubspace(Space parentSpace, String username, Locale locale) {
    throw new UnsupportedOperationException();
  }

  /**
   * Checks whether a space is a parent space: it has no parent of its own and
   * its template allows at least one sub-space template.
   *
   * @param space the {@link Space} to check
   * @return true when sub-spaces may hang under that space, else false
   */
  default boolean isParentSpace(Space space) {
    throw new UnsupportedOperationException();
  }
}
