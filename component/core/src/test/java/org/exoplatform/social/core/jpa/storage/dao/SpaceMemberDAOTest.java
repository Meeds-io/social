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
package org.exoplatform.social.core.jpa.storage.dao;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.exoplatform.social.core.identity.provider.OrganizationIdentityProvider;
import org.exoplatform.social.core.identity.provider.SpaceIdentityProvider;
import org.exoplatform.social.core.jpa.storage.dao.jpa.SpaceDAO;
import org.exoplatform.social.core.jpa.storage.entity.IdentityEntity;
import org.exoplatform.social.core.jpa.storage.entity.SpaceEntity;
import org.exoplatform.social.core.jpa.storage.entity.SpaceMemberEntity;
import org.exoplatform.social.core.jpa.test.BaseCoreTest;

import io.meeds.social.space.constant.SpaceRegistration;
import io.meeds.social.space.constant.SpaceMembershipStatus;
import io.meeds.social.space.constant.SpaceVisibility;

public class SpaceMemberDAOTest extends BaseCoreTest {

  private List<IdentityEntity> toDeleteIdentities = new ArrayList<>();

  private SpaceDAO spaceDAO;
  private SpaceMemberDAO spaceMemberDAO;
  private IdentityDAO identityDAO;

  @Override
  public void setUp() throws Exception {
    super.setUp();
    spaceDAO = getService(SpaceDAO.class);
    spaceMemberDAO = getService(SpaceMemberDAO.class);
    identityDAO = getService(IdentityDAO.class);
  }

  @Override
  public void tearDown() throws Exception {
    spaceDAO.deleteAll();
    for (IdentityEntity e : toDeleteIdentities) {
      identityDAO.delete(e);
    }
    super.tearDown();
  }

  public void testGetUserSpaces() throws Exception {
    String userId = "test";
    String spacePrettyName = "test";

    IdentityEntity userIdentity = createIdentity(userId, OrganizationIdentityProvider.NAME);
    identityDAO.create(userIdentity);

    toDeleteIdentities.add(userIdentity);

    IdentityEntity spaceIdentity = createIdentity(spacePrettyName, SpaceIdentityProvider.NAME);
    identityDAO.create(spaceIdentity);
    toDeleteIdentities.add(spaceIdentity);

    List<Long> spacesIds = spaceMemberDAO.getSpacesIdsByUserName(userId, 0, 10);
    assertTrue(spacesIds == null || spacesIds.isEmpty());

    SpaceEntity space = createSpace("test");
    addIdentityToSpace(space, SpaceMembershipStatus.MANAGER, userId);
    addIdentityToSpace(space, SpaceMembershipStatus.MEMBER, userId);
    spaceDAO.create(space);

    spacesIds = spaceMemberDAO.getSpacesIdsByUserName(userId, 0, 10);
    assertEquals(1, spacesIds.size());

    space = createSpace("test2");
    addIdentityToSpace(space, SpaceMembershipStatus.MANAGER, userId);
    addIdentityToSpace(space, SpaceMembershipStatus.MEMBER, userId);
    spaceIdentity = createIdentity("test2", SpaceIdentityProvider.NAME);
    identityDAO.create(spaceIdentity);
    toDeleteIdentities.add(spaceIdentity);
    spaceDAO.create(space);

    spacesIds = spaceMemberDAO.getSpacesIdsByUserName(userId, 0, 10);
    assertEquals(2, spacesIds.size());

    space = createSpace("testspace2");
    addIdentityToSpace(space, SpaceMembershipStatus.MANAGER, userId);
    spaceIdentity = createIdentity("testspace2", SpaceIdentityProvider.NAME);
    identityDAO.create(spaceIdentity);
    toDeleteIdentities.add(spaceIdentity);
    spaceDAO.create(space);

    spacesIds = spaceMemberDAO.getSpacesIdsByUserName(userId, 0, 10);
    assertEquals(2, spacesIds.size());

    space = createSpace("testspace3");
    addIdentityToSpace(space, SpaceMembershipStatus.PENDING, userId);
    spaceIdentity = createIdentity("testspace3", SpaceIdentityProvider.NAME);
    identityDAO.create(spaceIdentity);
    toDeleteIdentities.add(spaceIdentity);
    spaceDAO.create(space);

    spacesIds = spaceMemberDAO.getSpacesIdsByUserName(userId, 0, 10);
    assertEquals(2, spacesIds.size());
  }

  /**
   * The membership date is the date of the user's MEMBER row, never the date
   * of an ignored invitation stored before nor of a manager row stored after;
   * a user with no MEMBER row has none (EXO-95697). The other rows are stored
   * first, so a lookup that drops the status reads one of them.
   * Mutants: the status condition dropped; another status read; the status
   * argument ignored by the per-status lookup.
   */
  public void testGetSpaceMembershipDateReadsTheMemberRowOnly() {
    String userId = "joiner";
    String managerOnly = "manageronly";
    IdentityEntity spaceIdentity = createIdentity("joinedspace", SpaceIdentityProvider.NAME);
    identityDAO.create(spaceIdentity);
    toDeleteIdentities.add(spaceIdentity);

    Instant ignored = Instant.parse("2026-01-05T10:00:00Z");
    Instant joined = Instant.parse("2026-03-10T10:00:00Z");
    Instant promoted = Instant.parse("2026-06-20T10:00:00Z");
    SpaceEntity space = createSpace("joinedspace");
    addIdentityToSpace(space, SpaceMembershipStatus.IGNORED, userId, ignored);
    addIdentityToSpace(space, SpaceMembershipStatus.MANAGER, userId, promoted);
    addIdentityToSpace(space, SpaceMembershipStatus.MANAGER, managerOnly, promoted);
    space = spaceDAO.create(space);
    addIdentityToSpace(space, SpaceMembershipStatus.MEMBER, userId, joined);
    space = spaceDAO.update(space);

    assertEquals(joined.getEpochSecond(), spaceMemberDAO.getSpaceMembershipDate(space.getId(), userId).getEpochSecond());
    assertNull(spaceMemberDAO.getSpaceMembershipDate(space.getId(), managerOnly));
    assertNull(spaceMemberDAO.getSpaceMembershipDate(space.getId(), "nobody"));
    // the other lists read their own row: the manager row, the ignored invitation
    assertEquals(promoted.getEpochSecond(),
                 spaceMemberDAO.getSpaceMembershipDate(space.getId(), userId, SpaceMembershipStatus.MANAGER).getEpochSecond());
    assertEquals(ignored.getEpochSecond(),
                 spaceMemberDAO.getSpaceMembershipDate(space.getId(), userId, SpaceMembershipStatus.IGNORED).getEpochSecond());
    assertNull(spaceMemberDAO.getSpaceMembershipDate(space.getId(), managerOnly, SpaceMembershipStatus.MEMBER));
  }

  private SpaceEntity createSpace(String name) {
    SpaceEntity spaceEntity = new SpaceEntity();    
    spaceEntity.setAvatarLastUpdated(new Date());
    spaceEntity.setDescription("testDesc");
    spaceEntity.setDisplayName(name);
    spaceEntity.setGroupId(name+"GroupId");
    spaceEntity.setPrettyName(name);
    spaceEntity.setRegistration(SpaceRegistration.OPEN);
    spaceEntity.setUrl("testUrl");
    spaceEntity.setVisibility(SpaceVisibility.PRIVATE);
    spaceEntity.setBannerLastUpdated(new Date());
    return spaceEntity;
  }

  private void addIdentityToSpace(SpaceEntity spaceEntity, SpaceMembershipStatus status, String userId) {
    addIdentityToSpace(spaceEntity, status, userId, Instant.now());
  }

  /**
   * @param spaceEntity the space
   * @param status the membership status
   * @param userId the user name
   * @param createdDate the date the membership row was stored
   */
  private void addIdentityToSpace(SpaceEntity spaceEntity, SpaceMembershipStatus status, String userId, Instant createdDate) {
    SpaceMemberEntity mem = new SpaceMemberEntity();
    mem.setSpace(spaceEntity);
    mem.setStatus(status);
    mem.setUserId(userId);
    mem.setCreatedDate(createdDate);
    spaceEntity.getMembers().add(mem);
  }

  private IdentityEntity createIdentity(String id, String providerId) {
    IdentityEntity entity = new IdentityEntity();
    entity.setProviderId(providerId);
    entity.setRemoteId(id);
    entity.setEnabled(true);
    entity.setDeleted(false);
    return entity;
  }
}
