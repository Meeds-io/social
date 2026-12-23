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
package io.meeds.social.category.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.apache.commons.collections4.CollectionUtils;
import org.junit.Test;

import org.exoplatform.commons.ObjectAlreadyExistsException;
import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.metadata.MetadataService;
import org.exoplatform.social.metadata.favorite.FavoriteService;
import org.exoplatform.social.metadata.favorite.model.Favorite;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataType;
import org.exoplatform.social.metadata.tag.TagService;

import io.meeds.social.category.AbstractCategoryConfigurationTest;
import io.meeds.social.category.model.Category;
import io.meeds.social.category.model.CategoryFilter;
import io.meeds.social.category.model.CategoryObject;
import io.meeds.social.category.model.CategoryTree;
import io.meeds.social.space.plugin.SpaceCategoryPlugin;

import lombok.SneakyThrows;

public class CategoryLinkServiceTest extends AbstractCategoryConfigurationTest {


  /**
   * The bulk read answers a page of objects at once, and answers it exactly as the
   * single-object read would have, object by object.
   * <p>
   * That equivalence is the whole contract: the bulk call exists only so a caller
   * listing rows can stop asking once per row, and it is worth nothing if the two can
   * drift apart. It holds for ids in stored form - the bulk call does not put its ids
   * through the category plugin, as the caveat on CategoryLinkService#getLinkedIds
   * spells out - which is the form this test uses. An object with no category is
   * absent from the map rather than present with an empty list, so a caller can tell
   * "none" from "not asked for".
   */
  @Test
  @SneakyThrows
  public void testGetLinkedIdsInBulkAgreesWithThePerObjectRead() {
    Category rootCategory = categoryService.getRootCategory(getAdminGroupIdentityId());

    Space linkedSpace = new Space();
    linkedSpace.setRegistration(Space.OPEN);
    linkedSpace.setVisibility(Space.PUBLIC);
    linkedSpace = spaceService.createSpace(linkedSpace, ROOT_USER);
    CategoryObject linkedObject = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE,
                                                     linkedSpace.getId(),
                                                     linkedSpace.getSpaceId());
    categoryLinkService.link(rootCategory.getId(), linkedObject);

    // A second category on the same object is what makes the equivalence assertion below
    // bite: with a single link the two calls return one-element lists and any ordering
    // difference between them is invisible.
    Category secondCategory = new Category();
    secondCategory.setOwnerId(getAdminGroupIdentityId());
    secondCategory.setParentId(rootCategory.getId());
    secondCategory.setIcon("test-icon");
    secondCategory = categoryService.createCategory(secondCategory, ROOT_USER);
    categoryLinkService.link(secondCategory.getId(), linkedObject);

    Space unlinkedSpace = new Space();
    unlinkedSpace.setRegistration(Space.OPEN);
    unlinkedSpace.setVisibility(Space.PUBLIC);
    unlinkedSpace = spaceService.createSpace(unlinkedSpace, ROOT_USER);
    CategoryObject unlinkedObject = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE,
                                                       unlinkedSpace.getId(),
                                                       unlinkedSpace.getSpaceId());

    Map<String, List<Long>> linkedIds = categoryLinkService.getLinkedIds(SpaceCategoryPlugin.OBJECT_TYPE,
                                                                         List.of(linkedObject.getId(), unlinkedObject.getId()));

    // what the per-object call says, said for the whole page in one query - same
    // categories, same order, which only means something now the list has two entries
    assertEquals(2, linkedIds.get(linkedObject.getId()).size());
    assertEquals(categoryLinkService.getLinkedIds(linkedObject), linkedIds.get(linkedObject.getId()));
    assertTrue(linkedIds.get(linkedObject.getId()).contains(rootCategory.getId()));
    assertTrue(linkedIds.get(linkedObject.getId()).contains(secondCategory.getId()));
    // an object with no category is absent, not empty
    assertTrue(CollectionUtils.isEmpty(categoryLinkService.getLinkedIds(unlinkedObject)));
    assertNull(linkedIds.get(unlinkedObject.getId()));
  }

  @Test
  @SneakyThrows
  public void testIsLinked() {
    assertFalse(categoryLinkService.isLinked(12254689l, new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, "5566", 0l)));

    Space space = new Space();
    space.setRegistration(Space.OPEN);
    space.setVisibility(Space.PUBLIC);
    space = spaceService.createSpace(space, ROOT_USER);

    Category rootCategory = categoryService.getRootCategory(getAdminGroupIdentityId());
    CategoryObject object = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, space.getId(), space.getSpaceId());
    categoryLinkService.link(rootCategory.getId(), object);

    assertTrue(categoryLinkService.isLinked(rootCategory.getId(), object));
    assertEquals(1, categoryLinkService.getLinkedObjects(rootCategory.getId(), List.of(SpaceCategoryPlugin.OBJECT_TYPE), 0, 10).size());
  }

  @Test
  @SneakyThrows
  public void testLink() {
    assertThrows(ObjectNotFoundException.class, () -> categoryLinkService.link(12254689l, new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, "5566", 0l), MARY_USER));

    Category rootCategory = categoryService.getRootCategory(getAdminGroupIdentityId());
    assertThrows(IllegalAccessException.class, () -> categoryLinkService.link(rootCategory.getId(), new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, "5566", 0l), MARY_USER));

    Space space = new Space();
    space.setRegistration(Space.OPEN);
    space.setVisibility(Space.PUBLIC);
    space = spaceService.createSpace(space, ROOT_USER);
    CategoryObject object = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, space.getId(), space.getSpaceId());

    assertThrows(IllegalAccessException.class, () -> categoryLinkService.link(rootCategory.getId(), object, MARY_USER));

    categoryLinkService.link(rootCategory.getId(), object, ROOT_USER);
    assertThrows(ObjectAlreadyExistsException.class, () -> categoryLinkService.link(rootCategory.getId(), object, ROOT_USER));

    buildCategoryTree();
    CategoryFilter filter = new CategoryFilter(null, 0, 0, 1, 0, 1, false, false);
    CategoryTree categoryTree = categoryService.getCategoryTree(filter, MARY_USER, Locale.FRENCH);
    CategoryTree category = categoryTree.getCategories().getFirst();
    category.setLinkPermissions(Collections.singletonList(PLATFORM_USERS_PERMISSION));
    categoryService.updateCategory(category, JOHN_USER);

    assertFalse(categoryLinkService.isLinked(category.getId(), object));
    assertThrows(IllegalAccessException.class, () -> categoryLinkService.link(rootCategory.getId(), object, MARY_USER));
    assertFalse(categoryLinkService.isLinked(category.getId(), object));

    spaceService.addMember(space, MARY_USER);
    spaceService.setManager(space, MARY_USER, true);
    categoryLinkService.link(category.getId(), object, MARY_USER);
    assertTrue(categoryLinkService.isLinked(category.getId(), object));
  }

  @Test
  @SneakyThrows
  public void testUnLink() {
    assertThrows(ObjectNotFoundException.class, () -> categoryLinkService.unlink(12254689l, new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, "5566", 0l), MARY_USER));

    Category rootCategory = categoryService.getRootCategory(getAdminGroupIdentityId());
    assertThrows(IllegalAccessException.class, () -> categoryLinkService.unlink(rootCategory.getId(), new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, "5566", 0l), MARY_USER));

    Space space = new Space();
    space.setRegistration(Space.OPEN);
    space.setVisibility(Space.PUBLIC);
    space = spaceService.createSpace(space, ROOT_USER);
    CategoryObject object = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, space.getId(), space.getSpaceId());
    categoryLinkService.link(rootCategory.getId(), object, ROOT_USER);

    assertThrows(IllegalAccessException.class, () -> categoryLinkService.unlink(rootCategory.getId(), object, MARY_USER));

    assertTrue(categoryLinkService.isLinked(rootCategory.getId(), object));
    categoryLinkService.unlink(rootCategory.getId(), object, ROOT_USER);
    assertFalse(categoryLinkService.isLinked(rootCategory.getId(), object));

    categoryLinkService.link(rootCategory.getId(), object, ROOT_USER);
    rootCategory.setLinkPermissions(Collections.singletonList(PLATFORM_USERS_PERMISSION));
    categoryService.updateCategory(rootCategory, JOHN_USER);

    assertThrows(IllegalAccessException.class, () -> categoryLinkService.unlink(rootCategory.getId(), object, MARY_USER));
    assertTrue(categoryLinkService.isLinked(rootCategory.getId(), object));

    spaceService.addMember(space, MARY_USER);
    spaceService.setManager(space, MARY_USER, true);
    categoryLinkService.unlink(rootCategory.getId(), object, MARY_USER);
    assertFalse(categoryLinkService.isLinked(rootCategory.getId(), object));
  }

  @Test
  @SneakyThrows
  public void testLinkBySpaceIdentityIdDenormalizesCategoryIds() {
    Space space = new Space();
    space.setRegistration(Space.OPEN);
    space.setVisibility(Space.PUBLIC);
    space = spaceService.createSpace(space, ROOT_USER);

    Category rootCategory = categoryService.getRootCategory(getAdminGroupIdentityId());

    // Link the space using its social Identity id (how spaces are referenced
    // across the platform) instead of its technical id, as the MCP tooling does
    String spaceIdentityId = identityManager.getOrCreateSpaceIdentity(space.getPrettyName()).getId();
    CategoryObject object = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, spaceIdentityId, space.getSpaceId());
    categoryLinkService.link(rootCategory.getId(), object, ROOT_USER);

    // The link is stored/read-back under the normalized technical id
    assertTrue(categoryLinkService.isLinked(rootCategory.getId(), object));

    // And the denormalization listener kept space.categoryIds in sync
    restartTransaction();
    Space updatedSpace = spaceService.getSpaceById(space.getId());
    assertTrue(CollectionUtils.isNotEmpty(updatedSpace.getCategoryIds())
               && updatedSpace.getCategoryIds().contains(rootCategory.getId()));
  }

  @Test
  @SneakyThrows
  public void testGetLinkedObjects() {
    Category rootCategory = categoryService.getRootCategory(getAdminGroupIdentityId());

    Space space1 = new Space();
    space1.setRegistration(Space.OPEN);
    space1.setVisibility(Space.PUBLIC);
    space1 = spaceService.createSpace(space1, ROOT_USER);
    CategoryObject object1 = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, space1.getId(), space1.getSpaceId());

    Space space2 = new Space();
    space2.setRegistration(Space.OPEN);
    space2.setVisibility(Space.PUBLIC);
    space2 = spaceService.createSpace(space2, ROOT_USER);
    CategoryObject object2 = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, space2.getId(), space2.getSpaceId());

    List<CategoryObject> linkedObjects = categoryLinkService.getLinkedObjects(rootCategory.getId(),
                                                                              Collections.singletonList(SpaceCategoryPlugin.OBJECT_TYPE),
                                                                              0,
                                                                              10);
    assertTrue(linkedObjects.isEmpty());

    categoryLinkService.link(rootCategory.getId(), object1, ROOT_USER);
    categoryLinkService.link(rootCategory.getId(), object2, ROOT_USER);

    linkedObjects = categoryLinkService.getLinkedObjects(rootCategory.getId(),
                                                         Collections.singletonList(SpaceCategoryPlugin.OBJECT_TYPE),
                                                         0,
                                                         10);
    assertEquals(2, linkedObjects.size());

    linkedObjects = categoryLinkService.getLinkedObjects(rootCategory.getId(),
                                                         Collections.singletonList("notMatchingType"),
                                                         0,
                                                         10);
    assertTrue(linkedObjects.isEmpty());
  }

  @Test
  @SneakyThrows
  public void testGetLinkedObjectsByCategory() {
    Category rootCategory = categoryService.getRootCategory(getAdminGroupIdentityId());
    Category secondCategory = new Category();
    secondCategory.setOwnerId(getAdminGroupIdentityId());
    secondCategory.setParentId(rootCategory.getId());
    secondCategory.setIcon("test-icon");
    secondCategory = categoryService.createCategory(secondCategory, ROOT_USER);

    List<String> types = List.of("news", "notes");
    for (String objectId : List.of("1", "2", "3")) {
      categoryLinkService.link(rootCategory.getId(), new CategoryObject("news", objectId, 0));
      // distinct modification dates, the order under test
      Thread.sleep(10);
    }
    categoryLinkService.link(rootCategory.getId(), new CategoryObject("notes", "4", 0));
    categoryLinkService.link(secondCategory.getId(), new CategoryObject("notes", "1", 0));
    categoryLinkService.link(secondCategory.getId(), new CategoryObject("otherType", "5", 0));
    // a metadata item that is not a category link, on an object of an asked type
    getContainer().getComponentInstanceOfType(FavoriteService.class)
                  .createFavorite(new Favorite("news",
                                               "1",
                                               null,
                                               Long.parseLong(identityManager.getOrCreateUserIdentity(ROOT_USER).getId())));
    // an older link modified last: the order is the modification date one
    MetadataService metadataService = getContainer().getComponentInstanceOfType(MetadataService.class);
    MetadataItem oldestLink = metadataService.getMetadataItemsByMetadataTypeAndObject("category", new CategoryObject("news", "1", 0))
                                             .stream()
                                             .filter(item -> item.getMetadata().getId() == rootCategory.getId())
                                             .findFirst()
                                             .orElseThrow();
    oldestLink.setUpdatedDate(System.currentTimeMillis() + 60_000);
    metadataService.updateMetadataItem(oldestLink, oldestLink.getCreatorId(), false);

    Map<Long, List<CategoryObject>> linkedObjects = categoryLinkService.getLinkedObjectsByCategory(types);

    assertEquals(Set.of(rootCategory.getId(), secondCategory.getId()), linkedObjects.keySet());
    for (Category category : List.of(rootCategory, secondCategory)) {
      assertEquals(toKeys(categoryLinkService.getLinkedObjects(category.getId(), types, 0, 10)),
                   toKeys(linkedObjects.get(category.getId())));
    }
    assertEquals(List.of("news:1", "notes:4", "news:3", "news:2"), toKeys(linkedObjects.get(rootCategory.getId())));
    assertEquals(List.of("notes:1"), toKeys(linkedObjects.get(secondCategory.getId())));
    assertNull(categoryLinkService.getLinkedObjectsByCategory(List.of("unknownType")).get(rootCategory.getId()));
    assertTrue(categoryLinkService.getLinkedObjectsByCategory(Collections.emptyList()).isEmpty());
  }

  private List<String> toKeys(List<CategoryObject> objects) {
    return objects.stream().map(object -> object.getType() + ":" + object.getId()).toList();
  }

  @Test
  @SneakyThrows
  public void testLinkRefusesAMetadataThatIsNotACategory() {
    MetadataService metadataService = getContainer().getComponentInstanceOfType(MetadataService.class);
    Space space = new Space();
    space.setRegistration(Space.OPEN);
    space.setVisibility(Space.PUBLIC);
    space = spaceService.createSpace(space, ROOT_USER);
    CategoryObject object = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, space.getId(), space.getSpaceId());

    List<MetadataType> otherTypes = List.of(TagService.METADATA_TYPE, FavoriteService.METADATA_TYPE);
    for (MetadataType type : otherTypes) {
      Metadata metadata = metadataService.createMetadata(new Metadata(0l,
                                                                      type,
                                                                      "notACategory" + type.getName(),
                                                                      0l,
                                                                      Long.parseLong(identityManager.getOrCreateUserIdentity(ROOT_USER)
                                                                                                    .getId()),
                                                                      System.currentTimeMillis(),
                                                                      new HashMap<>()));
      long id = metadata.getId();
      assertThrows(IllegalArgumentException.class, () -> categoryLinkService.link(id, object));
      assertThrows(ObjectNotFoundException.class, () -> categoryLinkService.link(id, object, ROOT_USER));
      assertThrows(ObjectNotFoundException.class, () -> categoryLinkService.unlink(id, object, ROOT_USER));
      assertFalse(categoryLinkService.isLinked(id, object));
      assertTrue(CollectionUtils.isEmpty(metadataService.getMetadataItemsByMetadataAndObject(metadata.key(), object)));
      assertNull(categoryService.getCategory(id));
      assertThrows(ObjectNotFoundException.class, () -> categoryService.deleteCategory(id, ROOT_USER));
      assertNotNull(metadataService.getMetadataById(id));

      // an item linked to it by other means is not listed as a category entry
      metadataService.createMetadataItem(object, metadata.key(), metadata.getCreatorId());
      assertFalse(categoryLinkService.isLinked(id, object));
      categoryLinkService.unlink(id, object);
      assertEquals(1, metadataService.getMetadataItemsByMetadataAndObject(metadata.key(), object).size());
      assertTrue(categoryLinkService.getLinkedObjects(id, List.of(SpaceCategoryPlugin.OBJECT_TYPE), 0, 10).isEmpty());
      assertTrue(categoryService.getCategoryEntries(id, List.of(SpaceCategoryPlugin.OBJECT_TYPE), ROOT_USER, 0, 10)
                                .getItems()
                                .isEmpty());
    }
  }

  @Test
  @SneakyThrows
  public void testUpdateRefusesAMetadataThatIsNotACategory() {
    MetadataService metadataService = getContainer().getComponentInstanceOfType(MetadataService.class);
    Category rootCategory = categoryService.getRootCategory(getAdminGroupIdentityId());
    Metadata metadata = metadataService.createMetadata(new Metadata(0l,
                                                                    TagService.METADATA_TYPE,
                                                                    "notACategoryUpdate",
                                                                    getAdminGroupIdentityId(),
                                                                    getAdminGroupIdentityId(),
                                                                    System.currentTimeMillis(),
                                                                    new HashMap<>()));
    Category update = new Category();
    update.setId(metadata.getId());
    update.setOwnerId(getAdminGroupIdentityId());
    update.setParentId(rootCategory.getId());
    update.setIcon("test-icon");

    assertThrows(ObjectNotFoundException.class, () -> categoryService.updateCategory(update, ROOT_USER));

    Metadata unchanged = metadataService.getMetadataById(metadata.getId());
    assertEquals("notACategoryUpdate", unchanged.getName());
    assertEquals(TagService.METADATA_TYPE.getName(), unchanged.getTypeName());
  }

  @Test
  public void testLinkRefusesAnUnknownCategory() {
    CategoryObject object = new CategoryObject(SpaceCategoryPlugin.OBJECT_TYPE, "5566", 0l);
    assertThrows(IllegalArgumentException.class, () -> categoryLinkService.link(12254689l, object));
  }

}
