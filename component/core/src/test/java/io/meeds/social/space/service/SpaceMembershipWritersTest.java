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
package io.meeds.social.space.service;

import java.time.Instant;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

import org.apache.commons.lang3.ArrayUtils;
import org.slf4j.LoggerFactory;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.commons.persistence.impl.EntityManagerService;
import org.exoplatform.container.ExoContainer;
import org.exoplatform.container.ExoContainerContext;
import org.exoplatform.container.component.RequestLifeCycle;
import org.exoplatform.services.organization.Group;
import org.exoplatform.services.organization.Membership;
import org.exoplatform.services.organization.MembershipHandler;
import org.exoplatform.services.organization.OrganizationService;
import org.exoplatform.services.organization.User;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.jpa.storage.SpaceStorage;
import org.exoplatform.social.core.jpa.storage.dao.SpaceMemberDAO;
import org.exoplatform.social.core.jpa.storage.dao.jpa.SpaceDAO;
import org.exoplatform.social.core.jpa.storage.entity.SpaceEntity;
import org.exoplatform.social.core.jpa.storage.entity.SpaceMemberEntity;
import org.exoplatform.social.core.jpa.test.AbstractCoreTest;
import org.exoplatform.social.core.space.SpaceUtils;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.core.space.spi.SpaceLifeCycleEvent;
import org.exoplatform.social.core.space.spi.SpaceLifeCycleListener;
import org.exoplatform.social.core.storage.cache.SocialStorageCacheService;
import org.exoplatform.social.core.storage.cache.model.key.SpaceKey;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.meeds.social.space.constant.SpaceMembershipStatus;
import io.meeds.social.space.model.MembershipChange;
import io.meeds.social.space.model.MembershipChangeResult;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.LockModeType;

/**
 * Pins the member writers: each one writes its own user's rows, read under the
 * space's row lock, and a save or a rename of an existing space writes no member
 * row.
 */
public class SpaceMembershipWritersTest extends AbstractCoreTest {

  private static final String  MANAGER = "demo";

  private static final String  USER    = "mary";

  private static final String  OTHER   = "john";

  private SpaceStorage         spaceStorage;

  @Override
  protected void setUp() throws Exception {
    super.setUp();
    spaceStorage = getService(SpaceStorage.class);
    createIdentity("root");
    createIdentity(OTHER);
    createIdentity(USER);
    createIdentity(MANAGER);
  }

  public void testEachWriteKeepsTheRowsOfOtherUsers() throws Exception {
    Space space = createSpace();
    spaceService.addMember(space, USER);
    spaceService.setManager(spaceService.getSpaceById(space.getId()), USER, true);
    Space readSpace = spaceService.getSpaceById(space.getId());
    assertTrue(spaceService.isManager(readSpace, USER));

    spaceService.setManager(spaceService.getSpaceById(space.getId()), USER, false);
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));

    spaceService.addMember(copy(readSpace), OTHER);
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));

    Space avatarUpdate = copy(readSpace);
    avatarUpdate.setAvatarLastUpdated(System.currentTimeMillis());
    spaceStorage.saveSpace(avatarUpdate, false);
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));

    Space rename = copy(readSpace);
    rename.setDisplayName("renamed members space");
    rename.setPrettyName("renamed_members_space");
    spaceStorage.renameSpace(rename);
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, OTHER));
  }

  public void testAJoinKeepsTheRowsOfAUserTheOrganizationDoesNotFind() throws Exception {
    Space space = createSpace();
    Identity notFound = createUserAndIdentity("notFoundMember");
    spaceService.addMember(space, "notFoundMember");
    makeTheOrganizationNotFind(notFound);

    spaceService.addMember(spaceService.getSpaceById(space.getId()), OTHER);

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, "notFoundMember"));
  }

  /**
   * The removal of a user the organization does not find is decided on the
   * rows, and writes them all.
   */
  public void testRemovalWritesTheRowsOfAUserTheOrganizationDoesNotFind() throws Exception {
    Space space = createSpace();
    Identity notFound = createUserAndIdentity("removedNotFoundMember");
    spaceService.addMember(space, "removedNotFoundMember");
    spaceService.setManager(spaceService.getSpaceById(space.getId()), "removedNotFoundMember", true);
    makeTheOrganizationNotFind(notFound);

    Space read = read(space);
    List<String> warnings = logged(SpaceUtils.class.getName(),
                                   Level.WARN,
                                   () -> spaceService.removeMember(read, "removedNotFoundMember"));

    assertEquals(Collections.emptySet(), statuses(space, "removedNotFoundMember"));
    assertEquals(Collections.emptyList(), warnings);
  }

  /**
   * The revocation of a manager role from a user the organization does not find
   * writes their rows and links no group membership.
   */
  public void testAManagerRevocationWritesTheRowsOfAUserTheOrganizationDoesNotFind() throws Exception {
    Space space = createSpace();
    Identity notFound = createUserAndIdentity("revokedNotFoundManager");
    spaceService.addMember(space, "revokedNotFoundManager");
    spaceService.setManager(spaceService.getSpaceById(space.getId()), "revokedNotFoundManager", true);
    makeTheOrganizationNotFind(notFound);

    Space read = read(space);
    List<String> warnings = logged(SpaceUtils.class.getName(),
                                   Level.WARN,
                                   () -> spaceService.setManager(read, "revokedNotFoundManager", false));

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, "revokedNotFoundManager"));
    assertEquals(Collections.emptyList(), warnings);
  }

  /**
   * A member change of a user the organization does not find writes their rows
   * and links no group membership.
   */
  public void testAddingAUserTheOrganizationDoesNotFindWritesTheirRows() throws Exception {
    Space space = createSpace();
    Identity notFound = createUserAndIdentity("addedNotFoundMember");
    makeTheOrganizationNotFind(notFound);

    Space read = read(space);
    List<String> warnings = logged(SpaceUtils.class.getName(),
                                   Level.WARN,
                                   () -> spaceService.addMember(read, "addedNotFoundMember"));

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, "addedNotFoundMember"));
    String group = space.getGroupId().toLowerCase();
    assertTrue(warnings.toString(),
               warnings.stream().anyMatch(warning -> warning.contains("addednotfoundmember") && warning.contains(group)));
    assertTrue(getService(OrganizationService.class).getMembershipHandler()
                                                    .findMembershipsByUserAndGroup("addedNotFoundMember", space.getGroupId())
                                                    .isEmpty());
  }

  /**
   * Removing a member leaves the other users' rows as they are, except the
   * MEMBER row a manager lacks.
   */
  public void testTheOtherUsersKeepTheirRowsWhenAMemberLeaves() throws Exception {
    assertARemovalLeavesTheOtherRows(false);
  }

  public void testTheOtherUsersKeepTheirRowsWhenAManagerRedactorAndPublisherLeaves() throws Exception {
    assertARemovalLeavesTheOtherRows(true);
  }

  public void testAJoinOfAnInvitedUserWritesTheirMemberRow() throws Exception {
    Space space = createSpace();
    spaceService.addInvitedUser(space, USER);
    assertEquals(Set.of(SpaceMembershipStatus.INVITED), statuses(space, USER));

    spaceService.addMember(spaceService.getSpaceById(space.getId()), USER);

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
  }

  public void testAnInvitationOfAPendingUserWritesTheirMemberRow() throws Exception {
    Space space = createSpace(Space.VALIDATION);
    spaceService.addPendingUser(space, USER);
    assertEquals(Set.of(SpaceMembershipStatus.PENDING), statuses(space, USER));

    spaceService.addInvitedUser(spaceService.getSpaceById(space.getId()), USER);

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
  }

  public void testAnInvitationOfAMemberWritesNoRow() throws Exception {
    Space space = createSpace();
    Space readSpace = spaceService.getSpaceById(space.getId());
    spaceService.addMember(space, USER);

    spaceService.addInvitedUser(copy(readSpace), USER);

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
  }

  public void testAGrantToANonMemberWritesNoRow() throws Exception {
    Space space = createSpace();
    List<SpaceLifeCycleEvent> events = listen();
    try {
      spaceService.setManager(space, USER, true);
      spaceService.addPublisher(space, USER);
      spaceService.addRedactor(space, USER);

      assertEquals(Collections.emptySet(), statuses(space, USER));
      assertTrue(events.isEmpty());
    } finally {
      unlisten();
    }
  }

  public void testAGrantIsDecidedOnTheRowsRead() throws Exception {
    Space space = createSpace();
    spaceService.addMember(space, USER);
    Space handedSpace = spaceService.getSpaceById(space.getId());
    spaceService.removeMember(spaceService.getSpaceById(space.getId()), USER);

    spaceService.setManager(copy(handedSpace), USER, true);

    assertEquals(Collections.emptySet(), statuses(space, USER));
  }

  public void testAGrantARevocationAndARemovalWriteTheUsersRows() throws Exception {
    Space space = createSpace();
    spaceService.addMember(space, USER);
    spaceService.setManager(spaceService.getSpaceById(space.getId()), USER, true);
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER, SpaceMembershipStatus.MANAGER), statuses(space, USER));

    spaceService.setManager(spaceService.getSpaceById(space.getId()), USER, false);
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));

    spaceService.removeMember(spaceService.getSpaceById(space.getId()), USER);
    assertEquals(Collections.emptySet(), statuses(space, USER));
  }

  public void testAManagerRowAloneGetsItsMemberRowAtTheNextWrite() throws Exception {
    Space space = createSpace();
    insertManagerRowOnly(space, USER);
    assertEquals(Set.of(SpaceMembershipStatus.MANAGER), statuses(space, USER));

    spaceService.addMember(spaceService.getSpaceById(space.getId()), OTHER);

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER, SpaceMembershipStatus.MANAGER), statuses(space, USER));
  }

  /**
   * A manager row alone counts as a member: its removal removes a member, so
   * the user leaves the space. Mutant: deciding before the backfill removes a
   * manager only, and nobody leaves.
   */
  public void testRemovingAManagerRowAloneRemovesAMember() throws Exception {
    Space space = createSpace();
    insertManagerRowOnly(space, USER);

    MembershipChangeResult result = spaceStorage.changeMembership(space.getSpaceId(),
                                                                  USER,
                                                                  MembershipChange.of(Collections.emptySet(),
                                                                                      Set.of(SpaceMembershipStatus.MEMBER,
                                                                                             SpaceMembershipStatus.MANAGER)));

    assertTrue(result.removed().contains(SpaceMembershipStatus.MEMBER));
    assertEquals(Collections.emptySet(), statuses(space, USER));
  }

  /**
   * A manager row alone counts as a member: adding the user as a member adds
   * nothing, so nobody joins and nothing is written. Mutant: a manager not
   * counted as a member adds a member who already was one.
   */
  public void testAddingAManagerRowAloneAddsNoMember() throws Exception {
    Space space = createSpace();
    insertManagerRowOnly(space, USER);

    MembershipChangeResult result = spaceStorage.changeMembership(space.getSpaceId(),
                                                                  USER,
                                                                  MembershipChange.of(Set.of(SpaceMembershipStatus.MEMBER),
                                                                                      Collections.emptySet()));

    assertEquals(Collections.emptySet(), result.added());
    assertEquals(Set.of(SpaceMembershipStatus.MANAGER), statuses(space, USER));
  }

  public void testDemotingAManagerRowAloneLeavesAMemberRow() throws Exception {
    Space space = createSpace();
    insertManagerRowOnly(space, USER);

    spaceService.setManager(spaceService.getSpaceById(space.getId()), USER, false);

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
  }

  public void testARemovalIsDecidedOnTheRowsRead() throws Exception {
    Space space = createSpace();
    Space handedSpace = spaceService.getSpaceById(space.getId());
    spaceService.addMember(space, USER);
    spaceService.addPublisher(spaceService.getSpaceById(space.getId()), USER);
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER, SpaceMembershipStatus.PUBLISHER), statuses(space, USER));

    spaceService.removeMember(copy(handedSpace), USER);

    assertEquals(Collections.emptySet(), statuses(space, USER));
  }

  public void testAnIgnoreOfAMemberWritesNoRow() throws Exception {
    Space space = createSpace(Space.VALIDATION);
    spaceService.addPendingUser(space, USER);
    spaceService.addMember(spaceService.getSpaceById(space.getId()), USER);

    spaceService.setIgnored(space.getId(), USER);

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
  }

  public void testAnIgnoreTogglesTheIgnoredRow() throws Exception {
    Space space = createSpace();
    spaceService.addInvitedUser(space, USER);

    spaceService.setIgnored(space.getId(), USER);
    assertEquals(Set.of(SpaceMembershipStatus.IGNORED), statuses(space, USER));

    spaceService.setIgnored(space.getId(), USER);
    assertEquals(Collections.emptySet(), statuses(space, USER));
  }

  public void testConcurrentJoinsOfTwoUsersBothStore() throws Exception {
    Space space = createSpace();
    Space cachedSpace = spaceService.getSpaceById(space.getId());
    restartTransaction();

    runConcurrently(() -> spaceService.addMember(copy(cachedSpace), USER),
                    () -> spaceService.addMember(copy(cachedSpace), OTHER));

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, OTHER));
  }

  public void testConcurrentJoinsOfOneUserStoreOneRow() throws Exception {
    Space space = createSpace();
    Space cachedSpace = spaceService.getSpaceById(space.getId());
    restartTransaction();

    runConcurrently(() -> spaceService.addMember(copy(cachedSpace), USER),
                    () -> spaceService.addMember(copy(cachedSpace), USER));

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
  }

  /**
   * The locked read returns the entity the persistence context holds, locked,
   * with the rows as stored.
   */
  public void testFindForUpdateLocksAndRefreshesTheSpace() throws Exception {
    Space space = createSpace();
    EntityManager entityManager = getService(EntityManagerService.class).getEntityManager();
    EntityTransaction transaction = entityManager.getTransaction();
    boolean started = !transaction.isActive();
    if (started) {
      transaction.begin();
    }
    try {
      SpaceDAO spaceDAO = getService(SpaceDAO.class);
      SpaceEntity held = spaceDAO.find(space.getSpaceId());
      assertFalse(held.getMembers().isEmpty());
      entityManager.createQuery("DELETE FROM SocSpaceMember mem WHERE mem.space.id = :spaceId")
                   .setParameter("spaceId", space.getSpaceId())
                   .executeUpdate();
      assertFalse(held.getMembers().isEmpty());

      SpaceEntity locked = spaceDAO.findForUpdate(space.getSpaceId());

      assertSame(held, locked);
      assertTrue(locked.getMembers().isEmpty());
      assertEquals(LockModeType.PESSIMISTIC_WRITE, entityManager.getLockMode(locked));
      assertNull(spaceDAO.findForUpdate(-1L));
    } finally {
      if (started) {
        transaction.commit();
      }
    }
  }

  /**
   * A member change locks the space's row before it reads the user's rows. One
   * that adds and removes nothing reads no more, writes nothing and leaves the
   * cached space.
   */
  public void testAMemberChangeLocksFirstAndWritesOnlyWhatItChanges() throws Exception {
    Space space = createSpace();
    spaceService.addMember(space, USER);
    restartTransaction();
    MembershipChange addMember = MembershipChange.of(Set.of(SpaceMembershipStatus.MEMBER), Collections.emptySet());

    spaceStorage.getSpaceById(space.getSpaceId());
    List<String> statements = logged("org.hibernate.SQL", Level.DEBUG, () -> changeMembership(space, USER, addMember));
    assertEquals(statements.toString(), 2, statements.size());
    assertLock(statements.get(0));
    assertNotNull(getService(SocialStorageCacheService.class).getSpaceCache().get(new SpaceKey(space.getSpaceId())));

    statements = logged("org.hibernate.SQL", Level.DEBUG, () -> spaceStorage.ignoreSpace(space.getId(), USER));
    assertEquals(statements.toString(), 2, statements.size());
    assertLock(statements.get(0));

    restartTransaction();
    assertLock(logged("org.hibernate.SQL", Level.DEBUG, () -> changeMembership(space, OTHER, addMember)).get(0));
    restartTransaction();
    assertLock(logged("org.hibernate.SQL", Level.DEBUG, () -> spaceStorage.ignoreSpace(space.getId(), "root")).get(0));
  }

  /**
   * A member change that fails after it removed a row writes no row.
   */
  public void testAChangeThatFailsAfterARemovalWritesNoRow() throws Exception {
    Space space = createSpace();
    spaceService.addMember(read(space), USER);
    Set<String> rows = rows(space);
    MembershipChange change = MembershipChange.of(Collections.emptySet(), failingAfterTheFirst(SpaceMembershipStatus.MEMBER));

    try {
      changeMembership(space, USER, change);
      fail("the change fails");
    } catch (UnsupportedOperationException e) {
      assertEquals("fails after MEMBER", e.getMessage());
    }

    assertEquals(rows, rows(space));
  }

  /**
   * A change that writes nothing evicts a cached space that lists the user
   * otherwise than their rows.
   */
  public void testAChangeOfNothingEvictsACachedSpaceThatDiffers() throws Exception {
    Space space = createSpace();
    spaceService.addMember(read(space), USER);
    spaceService.setManager(read(space), USER, true);
    restartTransaction();
    assertTrue(spaceService.isManager(read(space), USER));
    deleteRowOnly(space, USER, SpaceMembershipStatus.MANAGER);
    // the cached space still lists the manager
    assertTrue(spaceService.isManager(read(space), USER));

    spaceService.setManager(read(space), USER, false);

    assertFalse(spaceService.isManager(read(space), USER));
  }

  public void testTwoUsersChangesWriteBothUsersRows() throws Exception {
    Space space = createSpace(Space.VALIDATION);
    spaceService.addMember(space, OTHER);
    spaceService.addPendingUser(spaceService.getSpaceById(space.getId()), USER);
    Space joinSpace = copy(spaceService.getSpaceById(space.getId()));
    Space grantSpace = copy(spaceService.getSpaceById(space.getId()));

    spaceService.addMember(joinSpace, USER);
    spaceService.setManager(grantSpace, OTHER, true);

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER, SpaceMembershipStatus.MANAGER), statuses(space, OTHER));
  }

  public void testAnAvatarSaveWritesNoMemberRow() throws Exception {
    Space space = createSpace();
    spaceService.addMember(space, USER);
    spaceService.addRedactor(spaceService.getSpaceById(space.getId()), USER);
    Space handedSpace = copy(spaceService.getSpaceById(space.getId()));

    spaceService.removeRedactor(spaceService.getSpaceById(space.getId()), USER);
    handedSpace.setAvatarLastUpdated(System.currentTimeMillis());
    spaceStorage.saveSpace(handedSpace, false);
    spaceService.updateSpaceAvatar(handedSpace, MANAGER);

    assertEquals(Set.of(SpaceMembershipStatus.MEMBER), statuses(space, USER));
  }

  public void testASaveOfTheSpaceAloneChangesNoMemberRow() throws Exception {
    Space space = createSpace(Space.VALIDATION);
    spaceService.addMember(space, USER);
    spaceService.addPendingUser(spaceService.getSpaceById(space.getId()), OTHER);
    insertManagerRowOnly(space, "root");
    Set<String> rows = rows(space);
    Space otherLists = copy(spaceService.getSpaceById(space.getId()));
    otherLists.setMembers(new String[] { "root" });
    otherLists.setManagers(new String[] { "root" });
    otherLists.setRedactors(new String[] { "root" });
    otherLists.setPublishers(new String[] { "root" });
    otherLists.setInvitedUsers(new String[] { "root" });
    otherLists.setPendingUsers(new String[] {});
    otherLists.setDescription("another description");

    spaceService.updateSpace(otherLists);
    assertEquals(rows, rows(space));

    spaceStorage.saveSpace(copy(otherLists), false);
    assertEquals(rows, rows(space));

    Space rename = copy(otherLists);
    rename.setDisplayName("renamed again");
    rename.setPrettyName("renamed_again");
    spaceStorage.renameSpace(rename);
    assertEquals(rows, rows(space));
  }

  public void testSpaceCreationWritesTheMemberRows() throws Exception {
    Space space = new Space();
    space.setDisplayName("created space");
    space.setPrettyName("created_space");
    space.setRegistration(Space.OPEN);
    space.setVisibility(Space.PUBLIC);

    space = spaceService.createSpace(space,
                                     MANAGER,
                                     List.of(identityManager.getOrCreateUserIdentity(USER),
                                             identityManager.getOrCreateUserIdentity(OTHER)));
    restartTransaction();

    assertEquals(Set.of(MANAGER + ":MEMBER", MANAGER + ":MANAGER", USER + ":INVITED", OTHER + ":INVITED"), rows(space));
  }

  /**
   * Each member writer calls its listeners once, in order, and a change that
   * writes nothing calls none, with one exception: addInvitedUser of a user who
   * holds an invitation.
   */
  public void testEachWriterCallsItsListenersOnce() throws Exception {
    Space space = createSpace(Space.VALIDATION);
    Recorder recorder = new Recorder();
    spaceService.registerSpaceLifeCycleListener(recorder);
    try {
      assertCalls(recorder, () -> spaceService.addPendingUser(read(space), USER), "ADD_PENDING_USER");
      assertCalls(recorder, () -> spaceService.addPendingUser(read(space), USER));
      assertCalls(recorder, () -> spaceService.removePendingUser(read(space), USER), "REMOVE_PENDING_USER");
      assertCalls(recorder, () -> spaceService.removePendingUser(read(space), USER));
      assertCalls(recorder, () -> spaceService.addInvitedUser(read(space), USER), "ADD_INVITED_USER");
      assertCalls(recorder, () -> spaceService.removeInvitedUser(read(space), USER), "DENY_INVITED_USER");
      assertCalls(recorder, () -> spaceService.removeInvitedUser(read(space), USER));
      assertCalls(recorder, () -> spaceService.addMember(read(space), USER), "JOINED");
      assertCalls(recorder, () -> spaceService.addMember(read(space), USER));
      assertCalls(recorder, () -> spaceService.addInvitedUser(read(space), USER));
      assertCalls(recorder, () -> spaceService.setManager(read(space), USER, true), "GRANTED_LEAD");
      assertCalls(recorder, () -> spaceService.setManager(read(space), USER, true));
      assertCalls(recorder, () -> spaceService.addRedactor(read(space), USER), "ADD_REDACTOR_USER");
      assertCalls(recorder, () -> spaceService.addRedactor(read(space), USER));
      assertCalls(recorder, () -> spaceService.addPublisher(read(space), USER), "ADD_PUBLISHER_USER");
      assertCalls(recorder, () -> spaceService.addPublisher(read(space), USER));
      assertCalls(recorder, () -> spaceService.setManager(read(space), USER, false), "REVOKED_LEAD");
      assertCalls(recorder, () -> spaceService.setManager(read(space), USER, false));
      assertCalls(recorder, () -> spaceService.removeRedactor(read(space), USER), "REMOVE_REDACTOR_USER");
      assertCalls(recorder, () -> spaceService.removeRedactor(read(space), USER));
      assertCalls(recorder, () -> spaceService.removePublisher(read(space), USER), "REMOVE_PUBLISHER_USER");
      assertCalls(recorder, () -> spaceService.removePublisher(read(space), USER));
      spaceService.setManager(read(space), USER, true);
      spaceService.addRedactor(read(space), USER);
      spaceService.addPublisher(read(space), USER);
      assertCalls(recorder,
                  () -> spaceService.removeMember(read(space), USER),
                  "REVOKED_LEAD",
                  "REMOVE_REDACTOR_USER",
                  "REMOVE_PUBLISHER_USER",
                  "LEFT");
      assertCalls(recorder, () -> spaceService.removeMember(read(space), USER));
      spaceService.addPendingUser(read(space), USER);
      assertCalls(recorder, () -> spaceService.addInvitedUser(read(space), USER), "JOINED", "ADD_INVITED_USER");
      spaceService.addInvitedUser(read(space), OTHER);
      assertCalls(recorder, () -> spaceService.addPendingUser(read(space), OTHER), "JOINED");
    } finally {
      spaceService.unregisterSpaceLifeCycleListener(recorder);
    }
  }

  /**
   * addInvitedUser calls the invitation listeners for a user who holds an
   * invitation and is neither a member nor pending, and they read the user among
   * the invited, whatever the space it is handed lists.
   */
  public void testTheInvitationListenersReadTheUserAmongTheInvited() throws Exception {
    Space space = createSpace();
    Space handedSpace = copy(read(space));
    Recorder recorder = new Recorder();
    spaceService.registerSpaceLifeCycleListener(recorder);
    try {
      spaceService.addInvitedUser(read(space), USER);

      recorder.calls.clear();
      spaceService.addInvitedUser(copy(handedSpace), USER);

      assertEquals(List.of("ADD_INVITED_USER [invitedUsers]"), recorder.calls);
      assertEquals(Set.of(SpaceMembershipStatus.INVITED), statuses(space, USER));

      spaceService.addMember(read(space), USER);
      insertInvitationRow(space, USER);
      recorder.calls.clear();
      spaceService.addInvitedUser(read(space), USER);

      assertEquals(Collections.emptyList(), recorder.calls);
    } finally {
      spaceService.unregisterSpaceLifeCycleListener(recorder);
    }
  }

  /**
   * When a member is removed, each list of the space loses them just before
   * the event of that list.
   */
  public void testListenersOfARemovalReadTheUserInTheListsNotYetLeft() throws Exception {
    Space space = createSpace();
    spaceService.addMember(read(space), OTHER);
    spaceService.addMember(read(space), USER);
    spaceService.setManager(read(space), USER, true);
    spaceService.addRedactor(read(space), USER);
    spaceService.addPublisher(read(space), USER);
    Recorder recorder = new Recorder();
    spaceService.registerSpaceLifeCycleListener(recorder);
    try {
      spaceService.removeMember(read(space), USER);

      assertEquals(List.of("REVOKED_LEAD [members, redactors, publishers]",
                           "REMOVE_REDACTOR_USER [members, publishers]",
                           "REMOVE_PUBLISHER_USER [members]",
                           "LEFT []"),
                   recorder.calls);
      assertEquals(Set.of(MANAGER, OTHER), recorder.membersAtLeave);
    } finally {
      spaceService.unregisterSpaceLifeCycleListener(recorder);
    }
  }

  /**
   * A removal calls each removal listener once and writes no member row, whatever
   * group memberships the user holds.
   */
  public void testARemovalCallsEachListenerOnceWhateverTheGroupMemberships() throws Exception {
    Space space = createSpace();
    Recorder recorder = new Recorder();
    spaceService.registerSpaceLifeCycleListener(recorder);
    try {
      assertOneRemoval(space, recorder, "memberGroup", false, List.of("member"), "LEFT");
      assertOneRemoval(space, recorder, "leadGroup", true, List.of("member", "manager"), "REVOKED_LEAD", "LEFT");
      assertOneRemoval(space, recorder, "anyGroup", true, List.of("*"), "REVOKED_LEAD", "LEFT");
      assertOneRemoval(space, recorder, "anyLeadGroup", true, List.of("*", "manager"), "REVOKED_LEAD", "LEFT");
      assertOneRemoval(space, recorder, "leadOnlyGroup", true, List.of("manager"), "REVOKED_LEAD", "LEFT");
    } finally {
      spaceService.unregisterSpaceLifeCycleListener(recorder);
    }
  }

  /**
   * A role revoked from a user whose only membership of the space's group is
   * "*" leaves them a member with their other roles, each with its own
   * membership of the group.
   */
  public void testARoleRevocationFromAnAnyMembershipAloneLeavesAMember() throws Exception {
    Space space = createSpace();
    Recorder recorder = new Recorder();
    spaceService.registerSpaceLifeCycleListener(recorder);
    try {
      BiConsumer<Space, String> noOtherRole = (read, username) -> {
      };
      BiConsumer<Space, String> revokeManager = (read, username) -> spaceService.setManager(read, username, false);
      List<String> any = List.of("*");
      Set<SpaceMembershipStatus> member = Set.of(SpaceMembershipStatus.MEMBER);
      Set<SpaceMembershipStatus> manager = Set.of(SpaceMembershipStatus.MEMBER, SpaceMembershipStatus.MANAGER);
      assertOneRevocation(space, recorder, "anyManager", any, false, noOtherRole, revokeManager, "REVOKED_LEAD", member);
      assertOneRevocation(space,
                          recorder,
                          "anyRedactor",
                          any,
                          false,
                          spaceService::addRedactor,
                          spaceService::removeRedactor,
                          "REMOVE_REDACTOR_USER",
                          manager);
      assertOneRevocation(space,
                          recorder,
                          "anyPublisher",
                          any,
                          false,
                          spaceService::addPublisher,
                          spaceService::removePublisher,
                          "REMOVE_PUBLISHER_USER",
                          manager);
      assertOneRevocation(space, recorder, "anyNotFound", any, true, noOtherRole, revokeManager, "REVOKED_LEAD", member);
    } finally {
      spaceService.unregisterSpaceLifeCycleListener(recorder);
    }
  }

  /**
   * A manager role revoked from a user who holds a second role leaves that role,
   * whether the user lacks the "member" membership or holds "*".
   */
  public void testAManagerRevocationLeavesTheOtherRole() throws Exception {
    Space space = createSpace();
    Recorder recorder = new Recorder();
    spaceService.registerSpaceLifeCycleListener(recorder);
    try {
      BiConsumer<Space, String> revokeManager = (read, username) -> spaceService.setManager(read, username, false);
      assertOneRevocation(space,
                          recorder,
                          "noMemberRedactor",
                          List.of("manager", "redactor"),
                          false,
                          spaceService::addRedactor,
                          revokeManager,
                          "REVOKED_LEAD",
                          Set.of(SpaceMembershipStatus.MEMBER, SpaceMembershipStatus.REDACTOR));
      assertOneRevocation(space,
                          recorder,
                          "anyManagerPublisher",
                          List.of("*"),
                          false,
                          spaceService::addPublisher,
                          revokeManager,
                          "REVOKED_LEAD",
                          Set.of(SpaceMembershipStatus.MEMBER, SpaceMembershipStatus.PUBLISHER));
    } finally {
      spaceService.unregisterSpaceLifeCycleListener(recorder);
    }
  }

  private void assertOneRevocation(Space space,
                                   Recorder recorder,
                                   String username,
                                   List<String> groupBefore,
                                   boolean notFound,
                                   BiConsumer<Space, String> grant,
                                   BiConsumer<Space, String> revocation,
                                   String call,
                                   Set<SpaceMembershipStatus> kept) throws Exception {
    Identity identity = createUserAndIdentity(username);
    spaceService.addMember(read(space), username);
    spaceService.setManager(read(space), username, true);
    grant.accept(read(space), username);
    setGroupMemberships(space, username, groupBefore);
    if (notFound) {
      makeTheOrganizationNotFind(identity);
    }

    restartTransaction();
    recorder.calls.clear();
    revocation.accept(read(space), username);

    assertEquals(username, List.of(call), recorder.calls.stream().map(recorded -> recorded.split(" ")[0]).toList());
    assertEquals(username, kept, statuses(space, username));
    assertEquals(username,
                 kept.stream().map(status -> status.name().toLowerCase()).sorted().toList(),
                 getService(OrganizationService.class).getMembershipHandler()
                                                      .findMembershipsByUserAndGroup(username, space.getGroupId())
                                                      .stream()
                                                      .map(Membership::getMembershipType)
                                                      .sorted()
                                                      .toList());
  }

  private void assertOneRemoval(Space space,
                                Recorder recorder,
                                String username,
                                boolean manager,
                                List<String> groupMemberships,
                                String... calls) throws Exception {
    createUserAndIdentity(username);
    spaceService.addMember(read(space), username);
    if (manager) {
      spaceService.setManager(read(space), username, true);
    }
    setGroupMemberships(space, username, groupMemberships);

    restartTransaction();
    recorder.calls.clear();
    Space read = read(space);
    List<String> statements = logged("org.hibernate.SQL", Level.DEBUG, () -> spaceService.removeMember(read, username));

    String state = groupMemberships.toString();
    assertEquals(state, List.of(calls), recorder.calls.stream().map(call -> call.split(" ")[0]).toList());
    assertTrue(state, statements.stream().noneMatch(statement -> statement.startsWith("insert into soc_spaces_members")));
    assertEquals(state, Collections.emptySet(), statuses(space, username));
    assertTrue(state,
               getService(OrganizationService.class).getMembershipHandler()
                                                    .findMembershipsByUserAndGroup(username, space.getGroupId())
                                                    .isEmpty());
  }

  /**
   * Sets the user's memberships of the space's group, calling no listener.
   */
  private void setGroupMemberships(Space space, String username, List<String> types) throws Exception {
    OrganizationService organizationService = getService(OrganizationService.class);
    MembershipHandler membershipHandler = organizationService.getMembershipHandler();
    for (Membership membership : new ArrayList<>(membershipHandler.findMembershipsByUserAndGroup(username, space.getGroupId()))) {
      membershipHandler.removeMembership(membership.getId(), false);
    }
    User user = organizationService.getUserHandler().findUserByName(username);
    Group group = organizationService.getGroupHandler().findGroupById(space.getGroupId());
    for (String type : types) {
      membershipHandler.linkMembership(user,
                                       group,
                                       organizationService.getMembershipTypeHandler().findMembershipType(type),
                                       false);
    }
  }

  private void makeTheOrganizationNotFind(Identity identity) throws Exception {
    getService(OrganizationService.class).getUserHandler().setEnabled(identity.getRemoteId(), false, true);
    identity.setEnable(false);
    identityManager.updateIdentity(identity);
  }

  private static Set<SpaceMembershipStatus> failingAfterTheFirst(SpaceMembershipStatus status) {
    return new AbstractSet<>() {
      @Override
      public Iterator<SpaceMembershipStatus> iterator() {
        return new Iterator<>() {
          private boolean read;

          @Override
          public boolean hasNext() {
            return true;
          }

          @Override
          public SpaceMembershipStatus next() {
            if (read) {
              throw new UnsupportedOperationException("fails after " + status);
            }
            read = true;
            return status;
          }
        };
      }

      @Override
      public int size() {
        return 2;
      }
    };
  }

  private Space read(Space space) {
    return spaceService.getSpaceById(space.getId());
  }

  /**
   * A removal writes the leaver's rows only: a member, a manager, an invited
   * user, a pending user and an ignored user the organization does not find keep
   * their rows.
   *
   * @param leaverHoldsRoles whether USER is also manager, redactor and publisher
   */
  private void assertARemovalLeavesTheOtherRows(boolean leaverHoldsRoles) throws Exception {
    Space space = createSpace(Space.VALIDATION);
    // each scene has users of its own
    String prefix = leaverHoldsRoles ? "rolesKept" : "kept";
    Identity member = createUserAndIdentity(prefix + "Member");
    Identity manager = createUserAndIdentity(prefix + "Manager");
    Identity invited = createUserAndIdentity(prefix + "Invited");
    Identity pending = createUserAndIdentity(prefix + "Pending");
    Identity ignored = createUserAndIdentity(prefix + "Ignored");
    spaceService.addMember(read(space), member.getRemoteId());
    spaceService.addMember(read(space), manager.getRemoteId());
    spaceService.setManager(read(space), manager.getRemoteId(), true);
    spaceService.addInvitedUser(read(space), invited.getRemoteId());
    spaceService.addPendingUser(read(space), pending.getRemoteId());
    spaceService.setIgnored(space.getId(), ignored.getRemoteId());
    spaceService.addMember(read(space), USER);
    if (leaverHoldsRoles) {
      spaceService.setManager(read(space), USER, true);
      spaceService.addRedactor(read(space), USER);
      spaceService.addPublisher(read(space), USER);
    }
    for (Identity identity : List.of(member, manager, invited, pending, ignored)) {
      makeTheOrganizationNotFind(identity);
    }
    assertEquals(Set.of(SpaceMembershipStatus.MEMBER, SpaceMembershipStatus.MANAGER),
                 statuses(space, manager.getRemoteId()));
    assertEquals(Set.of(SpaceMembershipStatus.PENDING), statuses(space, pending.getRemoteId()));
    assertEquals(Set.of(SpaceMembershipStatus.IGNORED), statuses(space, ignored.getRemoteId()));
    Set<String> others = rows(space).stream().filter(row -> !row.startsWith(USER + ":")).collect(Collectors.toSet());

    spaceService.removeMember(read(space), USER);

    assertEquals(others, rows(space));
  }

  private void changeMembership(Space space, String username, MembershipChange change) {
    try {
      spaceStorage.changeMembership(space.getSpaceId(), username, change);
    } catch (ObjectNotFoundException e) {
      throw new IllegalStateException(e);
    }
  }

  private void assertLock(String statement) {
    assertTrue(statement, statement.contains("from soc_spaces ") && statement.contains(" for update"));
  }

  /**
   * The messages, lower-cased on one line each, the logger receives from this
   * thread at the level or above while the task runs.
   */
  private List<String> logged(String loggerName, Level level, Runnable task) {
    Logger logger = (Logger) LoggerFactory.getLogger(loggerName);
    Level previous = logger.getLevel();
    ListAppender<ILoggingEvent> appender = new ListAppender<>();
    appender.start();
    logger.addAppender(appender);
    logger.setLevel(level);
    try {
      task.run();
    } finally {
      logger.setLevel(previous);
      logger.detachAppender(appender);
    }
    String thread = Thread.currentThread().getName();
    return appender.list.stream()
                        .filter(event -> thread.equals(event.getThreadName()) && event.getLevel().isGreaterOrEqual(level))
                        .map(event -> event.getFormattedMessage().replaceAll("\\s+", " ").trim().toLowerCase())
                        .toList();
  }

  private void assertCalls(Recorder recorder, Runnable change, String... types) {
    recorder.calls.clear();
    change.run();
    assertEquals(List.of(types), recorder.calls.stream().map(call -> call.split(" ")[0]).toList());
  }

  private Set<String> rows(Space space) {
    restartTransaction();
    List<Object[]> rows = getService(EntityManagerService.class)
        .getEntityManager()
        .createQuery("SELECT mem.userId, mem.status FROM SocSpaceMember mem WHERE mem.space.id = :spaceId", Object[].class)
        .setParameter("spaceId", space.getSpaceId())
        .getResultList();
    return rows.stream().map(row -> row[0] + ":" + row[1]).collect(Collectors.toSet());
  }

  private void deleteRowOnly(Space space, String username, SpaceMembershipStatus status) {
    getService(EntityManagerService.class).getEntityManager().clear();
    SpaceMemberDAO spaceMemberDAO = getService(SpaceMemberDAO.class);
    spaceMemberDAO.delete(spaceMemberDAO.getSpaceMemberShip(username, space.getSpaceId(), status));
    restartTransaction();
  }

  private void insertManagerRowOnly(Space space, String username) {
    getService(EntityManagerService.class).getEntityManager().clear();
    SpaceEntity spaceEntity = getService(SpaceDAO.class).find(space.getSpaceId());
    getService(SpaceMemberDAO.class).create(new SpaceMemberEntity(spaceEntity, username, SpaceMembershipStatus.MANAGER, Instant.now()));
    restartTransaction();
  }

  /**
   * Records each member event as its type and the lists of its space that name
   * its user.
   */
  private static final class Recorder implements SpaceLifeCycleListener {

    private final List<String> calls          = Collections.synchronizedList(new ArrayList<>());

    private final Set<String>  membersAtLeave = Collections.synchronizedSet(new HashSet<>());

    private void record(SpaceLifeCycleEvent event) {
      Space space = event.getSpace();
      String user = event.getTarget();
      List<String> lists = new ArrayList<>();
      addIfNamed(lists, "members", space.getMembers(), user);
      addIfNamed(lists, "managers", space.getManagers(), user);
      addIfNamed(lists, "redactors", space.getRedactors(), user);
      addIfNamed(lists, "publishers", space.getPublishers(), user);
      addIfNamed(lists, "invitedUsers", space.getInvitedUsers(), user);
      calls.add(event.getType().name() + " " + lists);
    }

    private void addIfNamed(List<String> lists, String name, String[] users, String user) {
      if (ArrayUtils.contains(users, user)) {
        lists.add(name);
      }
    }

    @Override
    public void joined(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void left(SpaceLifeCycleEvent event) {
      record(event);
      membersAtLeave.addAll(Arrays.asList(event.getSpace().getMembers()));
    }

    @Override
    public void grantedLead(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void revokedLead(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void addInvitedUser(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void removeInvitedUser(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void addPendingUser(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void removePendingUser(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void addRedactorUser(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void removeRedactorUser(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void addPublisherUser(SpaceLifeCycleEvent event) {
      record(event);
    }

    @Override
    public void removePublisherUser(SpaceLifeCycleEvent event) {
      record(event);
    }
  }

  private void insertInvitationRow(Space space, String username) {
    getService(EntityManagerService.class).getEntityManager().clear();
    SpaceEntity spaceEntity = getService(SpaceDAO.class).find(space.getSpaceId());
    getService(SpaceMemberDAO.class).create(new SpaceMemberEntity(spaceEntity,
                                                                  username,
                                                                  SpaceMembershipStatus.INVITED,
                                                                  Instant.now()));
    restartTransaction();
  }

  private Set<SpaceMembershipStatus> statuses(Space space, String username) {
    restartTransaction();
    // the rows are queried, the space's member collection holding one per status
    List<SpaceMembershipStatus> rows = getService(EntityManagerService.class)
        .getEntityManager()
        .createQuery("SELECT mem.status FROM SocSpaceMember mem WHERE mem.space.id = :spaceId AND mem.userId = :userId",
                     SpaceMembershipStatus.class)
        .setParameter("spaceId", space.getSpaceId())
        .setParameter("userId", username)
        .getResultList();
    Set<SpaceMembershipStatus> statuses = new HashSet<>(rows);
    assertEquals("one row per status", statuses.size(), rows.size());
    return statuses;
  }

  /**
   * Runs both tasks at once, each in its own request and transaction. The test
   * database runs HSQLDB in MVCC mode, where a SELECT ... FOR UPDATE does not
   * block another one; in LOCKS mode it waits for the holder's commit, as
   * PostgreSQL and MySQL do, so the tasks run in that mode.
   */
  private void runConcurrently(Runnable first, Runnable second) throws Exception {
    setTransactionControl("LOCKS");
    try {
      runConcurrentlyWithLocks(first, second);
    } finally {
      setTransactionControl("MVCC");
    }
  }

  private void setTransactionControl(String mode) {
    restartTransaction();
    EntityManager entityManager = getService(EntityManagerService.class).getEntityManager();
    boolean active = entityManager.getTransaction().isActive();
    if (!active) {
      entityManager.getTransaction().begin();
    }
    entityManager.createNativeQuery("SET DATABASE TRANSACTION CONTROL " + mode).executeUpdate();
    entityManager.getTransaction().commit();
    if (active) {
      entityManager.getTransaction().begin();
    }
  }

  private void runConcurrentlyWithLocks(Runnable first, Runnable second) throws Exception {
    ExoContainer container = getContainer();
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      List<Future<?>> futures = new ArrayList<>();
      for (Runnable task : List.of(first, second)) {
        futures.add(executor.submit(() -> {
          ExoContainerContext.setCurrentContainer(container);
          start.await();
          RequestLifeCycle.begin(container);
          try {
            task.run();
          } finally {
            RequestLifeCycle.end();
          }
          return null;
        }));
      }
      start.countDown();
      for (Future<?> future : futures) {
        future.get(60, TimeUnit.SECONDS);
      }
    } finally {
      executor.shutdownNow();
    }
  }

  private List<SpaceLifeCycleEvent> listened;

  private SpaceLifeCycleListener listener;

  private List<SpaceLifeCycleEvent> listen() {
    listened = Collections.synchronizedList(new ArrayList<>());
    listener = new SpaceLifeCycleListener() {
      @Override
      public void grantedLead(SpaceLifeCycleEvent event) {
        listened.add(event);
      }

      @Override
      public void addPublisherUser(SpaceLifeCycleEvent event) {
        listened.add(event);
      }

      @Override
      public void addRedactorUser(SpaceLifeCycleEvent event) {
        listened.add(event);
      }
    };
    spaceService.registerSpaceLifeCycleListener(listener);
    return listened;
  }

  private void unlisten() {
    spaceService.unregisterSpaceLifeCycleListener(listener);
  }

  private Space copy(Space space) {
    Space copy = new Space();
    copy.setId(space.getId());
    copy.setDisplayName(space.getDisplayName());
    copy.setPrettyName(space.getPrettyName());
    copy.setGroupId(space.getGroupId());
    copy.setUrl(space.getUrl());
    copy.setRegistration(space.getRegistration());
    copy.setVisibility(space.getVisibility());
    copy.setDescription(space.getDescription());
    copy.setExtendedProperties(space.getExtendedProperties());
    copy.setManagers(space.getManagers());
    copy.setMembers(space.getMembers());
    copy.setRedactors(space.getRedactors());
    copy.setPublishers(space.getPublishers());
    copy.setInvitedUsers(space.getInvitedUsers());
    copy.setPendingUsers(space.getPendingUsers());
    copy.setCreatedTime(space.getCreatedTime());
    copy.setPublicSiteVisibility(space.getPublicSiteVisibility());
    return copy;
  }

  private Space createSpace() throws Exception {
    return createSpace(Space.OPEN);
  }

  private Space createSpace(String registration) throws Exception {
    Space space = new Space();
    space.setDisplayName("members space");
    space.setPrettyName("members_space");
    space.setRegistration(registration);
    space.setVisibility(Space.PUBLIC);
    space.setGroupId(SpaceUtils.createGroup(space.getDisplayName(), MANAGER));
    space.setUrl(space.getPrettyName());
    space.setManagers(new String[] { MANAGER });
    space.setMembers(new String[] { MANAGER });
    space.setEditor(MANAGER);
    space = spaceStorage.saveSpace(space, true);
    restartTransaction();
    return spaceService.getSpaceById(space.getId());
  }

}
