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
package org.exoplatform.social.metadata;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

import org.exoplatform.commons.exception.ObjectNotFoundException;
import org.exoplatform.container.component.ComponentPlugin;
import org.exoplatform.social.common.ObjectAlreadyExistsException;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.core.space.model.Space;
import org.exoplatform.social.metadata.model.Metadata;
import org.exoplatform.social.metadata.model.MetadataItem;
import org.exoplatform.social.metadata.model.MetadataKey;
import org.exoplatform.social.metadata.model.MetadataObject;
import org.exoplatform.social.metadata.model.MetadataType;

/**
 * A Service to manage Metadata of any content of any type. This
 * Service will allow to store additional Metadata to contents without defining
 * additional Services or Storage layers to allow to extends content definition
 */
public interface MetadataService {

  /**
   * Creates a new {@link Metadata} object
   * 
   * @param metadata {@link Metadata}
   * @param userIdentityId {@link Identity} identifier of the creator
   * @return created {@link Metadata}
   */
  Metadata createMetadata(Metadata metadata, long userIdentityId);

  /**
   * Creates a new {@link Metadata} object
   * 
   * @param metadata {@link Metadata}
   * @return created {@link Metadata}
   */
  Metadata createMetadata(Metadata metadata);

  /**
   * Updates a {@link Metadata} object
   *
   * @param metadata {@link Metadata}
   * @param userIdentityId {@link Identity} identifier of the creator
   * @return updated {@link Metadata}
   */
  Metadata updateMetadata(Metadata metadata, long userIdentityId);

  /**
   * Updates a {@link Metadata} object
   *
   * @param metadata {@link Metadata}
   * @return updated {@link Metadata}
   */
  default Metadata updateMetadata(Metadata metadata) {
    throw new UnsupportedOperationException();
  }

    /**
   * Deletes a {@link Metadata} by a given {@link Metadata} identifier
   * 
   * @param metadataId {@link Metadata} technical identifier
   * @return Deleted {@link Metadata}
   */
  Metadata deleteMetadataById(long metadataId);

  /**
   * Deletes all {@link MetadataItem} by a given {@link Space} identifier
   * 
   * @param spaceId {@link Space} technical identifier
   * @return deleted items count
   */
  int deleteMetadataBySpaceId(long spaceId);

  /**
   * Deletes all {@link MetadataItem} by a given {@link Space} identifier and
   * audience {@link Identity} identifier
   * 
   * @param spaceId
   * @param audienceId
   * @return deleted items count
   */
  int deleteMetadataBySpaceIdAndAudienceId(long spaceId, long audienceId);

  /**
   * Retrieves a {@link Metadata} identified by a unique constraint for
   * 'Metadata Type', 'Metadata Name' and 'Metadata Audience'.
   * 
   * @param metadataKey {@link MetadataKey} that contains {@link MetadataType}
   *          name {@link Metadata} name and {@link Metadata} audience
   * @return {@link Metadata} if found, else null
   */
  Metadata getMetadataByKey(MetadataKey metadataKey);

  /**
   * Retrieves a {@link Metadata} identified by its technical identifier
   * 
   * @param id technical identifier
   * @return {@link Metadata} if found, else null
   */
  Metadata getMetadataById(long id);

  /**
   * Creates a new Metadata Item. When the metadata with the designated key
   * doesn't exists, it will create a new one
   * 
   * @param metadataObject object to store
   * @param metadataKey {@link MetadataKey} that contains {@link MetadataType}
   *          name {@link Metadata} name and {@link Metadata} audience
   * @param userIdentityId {@link Identity} technical identifier designating the
   *          user making the operation
   * @return Created {@link MetadataItem}
   * @throws ObjectAlreadyExistsException when the {@link MetadataTypePlugin}
   *           doesn't allow multiple objects per {@link Metadata} and an object
   *           is already associated to the designated {@link Metadata}
   */
  MetadataItem createMetadataItem(MetadataObject metadataObject,
                                  MetadataKey metadataKey,
                                  long userIdentityId) throws ObjectAlreadyExistsException;

  /**
   * Creates a new Metadata Item. When the metadata with the designated key
   * doesn't exists, it will create a new one
   *
   * @param metadataObject object to store
   * @param metadataKey {@link MetadataKey} that contains {@link MetadataType}
   *          name {@link Metadata} name and {@link Metadata} audience
   * @param properties {@link Map} properties of {@link MetadataItem}
   * @param userIdentityId {@link Identity} technical identifier designating the
   *          user making the operation
   * @param broadcast whether broadcast event after creating or not
   * @return Created {@link MetadataItem}
   * @throws ObjectAlreadyExistsException when the {@link MetadataTypePlugin}
   *           doesn't allow multiple objects per {@link Metadata} and an object
   *           is already associated to the designated {@link Metadata}
   */
  MetadataItem createMetadataItem(MetadataObject metadataObject,
                                  MetadataKey metadataKey,
                                  Map<String, String> properties,
                                  long userIdentityId,
                                  boolean broadcast) throws ObjectAlreadyExistsException;

  /**
   * Creates a new Metadata Item. When the metadata with the designated key
   * doesn't exists, it will create a new one
   *
   * @param metadataObject object to store
   * @param metadataKey {@link MetadataKey} that contains {@link MetadataType}
   *          name {@link Metadata} name and {@link Metadata} audience
   * @param properties {@link Map} properties of {@link MetadataItem}
   * @param userIdentityId {@link Identity} technical identifier designating the
   *          user making the operation
   * @return Created {@link MetadataItem}
   * @throws ObjectAlreadyExistsException when the {@link MetadataTypePlugin}
   *           doesn't allow multiple objects per {@link Metadata} and an object
   *           is already associated to the designated {@link Metadata}
   */
  MetadataItem createMetadataItem(MetadataObject metadataObject,
                                  MetadataKey metadataKey,
                                  Map<String, String> properties,
                                  long userIdentityId) throws ObjectAlreadyExistsException;

  /**
   * Creates a new Metadata Item. When the metadata with the designated key
   * doesn't exists, it will create a new one
   *
   * @param metadataObject object to store
   * @param metadataKey {@link MetadataKey} that contains {@link MetadataType}
   *          name {@link Metadata} name and {@link Metadata} audience
   * @param properties {@link Map} properties of {@link MetadataItem}
   * @param broadcast whether broadcast event after creating or not
   * @return Created {@link MetadataItem}
   * @throws ObjectAlreadyExistsException when the {@link MetadataTypePlugin}
   *           doesn't allow multiple objects per {@link Metadata} and an object
   *           is already associated to the designated {@link Metadata}
   */
  MetadataItem createMetadataItem(MetadataObject metadataObject,
                                  MetadataKey metadataKey,
                                  Map<String, String> properties,
                                  boolean broadcast) throws ObjectAlreadyExistsException;

  /**
   * Creates a new Metadata Item. When the metadata with the designated key
   * doesn't exists, it will create a new one
   *
   * @param metadataObject object to store
   * @param metadataKey {@link MetadataKey} that contains {@link MetadataType}
   *          name {@link Metadata} name and {@link Metadata} audience
   * @param properties {@link Map} properties of {@link MetadataItem}
   * @return Created {@link MetadataItem}
   * @throws ObjectAlreadyExistsException when the {@link MetadataTypePlugin}
   *           doesn't allow multiple objects per {@link Metadata} and an object
   *           is already associated to the designated {@link Metadata}
   */
  MetadataItem createMetadataItem(MetadataObject metadataObject,
                                  MetadataKey metadataKey,
                                  Map<String, String> properties) throws ObjectAlreadyExistsException;

  /**
   * Replaces, in one transaction, the items that an object has for several
   * users, each under the user's own metadata of a type: the metadata whose
   * name and audience are the user identity id. The items of each user are
   * replaced by a new one that the user creates, and a missing metadata is
   * created. The number of reads doesn't depend on the number of users. The
   * events of the created metadatas and items are broadcast once the
   * transaction is committed. On a thread that is already in a transaction,
   * they are broadcast before its commit, and a failure marks that transaction
   * rollback-only.
   * <p>
   * Nothing is written when one user's write fails, or when one of the
   * replaced items is deleted meanwhile. An item that another thread writes for
   * one of the users and the object after the reads of this call isn't seen:
   * the object then has two items for that user, until they are deleted or
   * replaced.
   *
   * @param metadataTypeName name of a registered metadata type
   * @param object {@link MetadataObject} of the items
   * @param userIdentityIds distinct identity ids of the users
   * @param propertiesProvider gives the properties of a user's new item, from
   *          the user identity id and the items it replaces
   * @return the created items, in the order of the users
   * @throws java.util.ConcurrentModificationException when one of the replaced
   *           items is deleted meanwhile
   */
  List<MetadataItem> replaceUsersMetadataItems(String metadataTypeName,
                                               MetadataObject object,
                                               List<Long> userIdentityIds,
                                               BiFunction<Long, List<MetadataItem>, Map<String, String>> propertiesProvider);

  /**
   * @param metadataItem {@link MetadataItem}
   * @param userIdentityId {@link Identity} technical identifier designating the
   *          user making the operation
   * @param broadcast whether broadcast event after updating or not
   * @return Updated {@link MetadataItem}
   */
  MetadataItem updateMetadataItem(MetadataItem metadataItem, long userIdentityId, boolean broadcast);

  /**
   * @param metadataItem {@link MetadataItem}
   * @param userIdentityId {@link Identity} technical identifier designating the
   *          user making the operation
   * @return Updated {@link MetadataItem}
   */
  MetadataItem updateMetadataItem(MetadataItem metadataItem, long userIdentityId);

  /**
   * @param itemId {@link MetadataItem} technical identifier
   * @param userIdentityId {@link Identity} technical identifier designating the
   *          user making the operation
   * @return Deleted {@link MetadataItem}
   * @throws ObjectNotFoundException when the {@link MetadataItem} isn't found
   */
  MetadataItem deleteMetadataItem(long itemId, long userIdentityId) throws ObjectNotFoundException;

  /**
   * @param itemId {@link MetadataItem} technical identifier
   * @param broadcast whether broadcast event after deleting or not
   * @return Deleted {@link MetadataItem}
   * @throws ObjectNotFoundException when the {@link MetadataItem} isn't found
   */
  MetadataItem deleteMetadataItem(long itemId, boolean broadcast) throws ObjectNotFoundException;

  /**
   * Deletes Metadata items for a given {@link MetadataItem} objectId and
   * objectType. This is generally called when the associated object has been
   * removed (activity removed, comment removed ...)
   * 
   * @param object {@link MetadataObject} that defines an objectType (an object
   *          type identifier like, ACTIVITY, COMMENT, NOTE, FILE ...) and an
   *          objectId (the object technical identifier. In general we use here
   *          the DB identifier of the object).
   */
  void deleteMetadataItemsByObject(MetadataObject object);

  /**
   * Deletes the items of a {@link MetadataType}, under every {@link Metadata} of
   * it, that a user created in a space. Each deleted item is announced
   * 
   * @param metadataTypeName {@link MetadataType} name
   * @param spaceId {@link Space} id
   * @param userIdentityId {@link Identity} id
   * @deprecated for the items of one {@link Metadata}, use
   *             {@link #deleteByMetadataKeyAndSpaceIdAndCreatorId(MetadataKey, long, long)}
   */
  @Deprecated(forRemoval = true, since = "8.0.0")
  void deleteByMetadataTypeAndSpaceIdAndCreatorId(String metadataTypeName, long spaceId, long userIdentityId);

  /**
   * Deletes the items of a {@link MetadataType}, under every {@link Metadata} of
   * it, that a user created. Each deleted item is announced
   * 
   * @param metadataTypeName {@link MetadataType} name
   * @param userIdentityId {@link Identity} id
   * @deprecated for the items of one {@link Metadata}, use
   *             {@link #deleteByMetadataKeyAndCreatorId(MetadataKey, long)}
   */
  @Deprecated(forRemoval = true, since = "8.0.0")
  void deleteByMetadataTypeAndCreatorId(String metadataTypeName, long userIdentityId);

  /**
   * Deletes with bulk statements the items that a user created in the
   * {@link Metadata} of a key. Each deleted item is announced, without its
   * properties
   *
   * @param metadataKey {@link MetadataKey} of the {@link Metadata}
   * @param userIdentityId {@link Identity} id of the creator of the items
   */
  void deleteByMetadataKeyAndCreatorId(MetadataKey metadataKey, long userIdentityId);

  /**
   * Deletes with bulk statements the items of one space that a user created in
   * the {@link Metadata} of a key. Each deleted item is announced, without its
   * properties
   *
   * @param metadataKey {@link MetadataKey} of the {@link Metadata}
   * @param spaceId {@link Space} technical identifier
   * @param userIdentityId {@link Identity} id of the creator of the items
   */
  void deleteByMetadataKeyAndSpaceIdAndCreatorId(MetadataKey metadataKey, long spaceId, long userIdentityId);

  /**
   * Deletes Metadata items for a given {@link Metadata} type, objectId and
   * objectType. This is generally called when the associated object has been
   * removed (activity removed, comment removed ...)
   *
   * @param metadataType {@link Metadata} type
   * @param object {@link MetadataObject} that defines an objectType (an object
   *          type identifier like, ACTIVITY, COMMENT, NOTE, FILE ...) and an
   *          objectId (the object technical identifier. In general we use here
   *          the DB identifier of the object).
   */
  void deleteMetadataItemsByMetadataTypeAndObject(String metadataType, MetadataObject object);

  /**
   * Shares/copy the {@link MetadataItem} list of a shared object to the newly
   * created object.
   * 
   * @param sourceObject {@link MetadataObject} that defines an objectType (an
   *          object type identifier like, ACTIVITY, COMMENT, NOTE, FILE ...)
   *          and an objectId (the object technical identifier. In general we
   *          use here the DB identifier of the object).
   * @param targetObjectId target content that will receive the metadata items
   * @param audienceId targeted audience {@link Identity} identifier
   * @param creatorId {@link Identity} identifier of user sharing object
   * @return newly created {@link MetadataItem} associated to targetObjectId
   */
  List<MetadataItem> shareMetadataItemsByObject(MetadataObject sourceObject,
                                                String targetObjectId,
                                                long audienceId,
                                                long creatorId);

  /**
   * return {@link Set} of {@link Metadata} names associated to a given object
   * 
   * @param object {@link MetadataObject} used to search items
   * @return {@link Set} of {@link Metadata} name
   */
  Set<String> getMetadataNamesByObject(MetadataObject object);

  /**
   * return {@link List} of {@link Metadata} names associated to a given
   * metadata type, object type and object id. The returned list is sorted
   * descending by id.
   * 
   * @param metadataTypeName
   * @param objectType
   * @param objectId
   * @return {@link List} of metadata names
   */
  List<String> getMetadataNamesByMetadataTypeAndObject(String metadataTypeName, String objectType, String objectId);

  /**
   * Retrieves list of metadata names associated with a specific metadata type,
   * object type, and object ID.
   *
   * @param metadataTypeName The name of the metadata type used to filter the
   *          results.
   * @param objectType The type of the object that the metadata is associated
   *          with.
   * @param objectId The unique identifier of the object to filter the metadata
   *          by.
   * @param offset The number of records to skip before starting to return
   *          results (used for pagination).
   * @param limit The maximum number of results to return (used for pagination).
   * @return A {@link List} of {@link String} containing the metadata names
   *         associated with the specified metadata type, object type, and
   *         object ID, sorted in descending order by the metadata ID.
   */
  List<String> getMetadataNamesByMetadataTypeAndObject(String metadataTypeName,
                                                       String objectType,
                                                       String objectId,
                                                       int offset,
                                                       int limit);

  /**
   * Retrieves the list of Metadata attached to an object identified by its name
   * and identifier
   * 
   * @param object {@link MetadataObject} that defines an objectType (an object
   *          type identifier like, ACTIVITY, COMMENT, NOTE, FILE ...) and an
   *          objectId (the object technical identifier. In general we use here
   *          the DB identifier of the object).
   * @return {@link List} of linked {@link MetadataItem}
   */
  List<MetadataItem> getMetadataItemsByObject(MetadataObject object);

  /**
   * Retrieves the list of Metadata items attached to an object, leaving out the
   * items of one {@link Metadata} type: they are excluded by the query itself,
   * thus never loaded
   *
   * @param object {@link MetadataObject} that defines an objectType and an
   *          objectId
   * @param excludedMetadataType {@link Metadata} type name to leave out
   * @return {@link List} of linked {@link MetadataItem}, ordered as
   *         {@link #getMetadataItemsByObject(MetadataObject)}
   */
  List<MetadataItem> getMetadataItemsByObjectExcludingType(MetadataObject object, String excludedMetadataType);

  /**
   * Retrieves, in one query, the items of one {@link Metadata} attached to
   * several objects
   *
   * @param metadataKey {@link MetadataKey} of the metadata
   * @param objects {@link MetadataObject} list, identified by their type and id
   * @return {@link List} of linked {@link MetadataItem} across the given
   *         objects, most recently created first
   */
  List<MetadataItem> getMetadataItemsByMetadataAndObjects(MetadataKey metadataKey, List<MetadataObject> objects);

  /**
   * Retrieves the Metadata items of several objects of one type, whatever their
   * metadata type: for each object, what
   * {@link #getMetadataItemsByObject(MetadataObject)} gives for it, in the same
   * order.
   *
   * @param objectType the objects' type, like FILE, ACTIVITY or NOTE
   * @param objectIds the ids of the objects to read, in the form they are
   *          stored in, letter case included; an id given twice is read once
   * @return the {@link MetadataItem}s of each object by its id as stored; an
   *         object without any item is absent from the map
   */
  default Map<String, List<MetadataItem>> getMetadataItemsByObjects(String objectType, List<String> objectIds) {
    Map<String, List<MetadataItem>> metadataItemsByObject = new HashMap<>();
    if (objectIds != null) {
      for (String objectId : objectIds.stream().distinct().toList()) {
        List<MetadataItem> metadataItems = getMetadataItemsByObject(new MetadataObject(objectType, objectId));
        if (metadataItems != null && !metadataItems.isEmpty()) {
          metadataItemsByObject.put(objectId, metadataItems);
        }
      }
    }
    return metadataItemsByObject;
  }

  /**
   * Retrieves the list of Metadata items attached to a given {@link Metadata}
   * type and an object identified by its name and identifier
   *
   * @param metadataType {@link Metadata} type
   * @param object {@link MetadataObject} that defines an objectType (an object
   *          type identifier like, ACTIVITY, COMMENT, NOTE, FILE ...) and an
   *          objectId (the object technical identifier. In general we use here
   *          the DB identifier of the object).
   * @return {@link List} of linked {@link MetadataItem}
   */
  List<MetadataItem> getMetadataItemsByMetadataTypeAndObject(String metadataType, MetadataObject object);

  /**
   * Retrieves the {@link MetadataItem} of several objects of one type at once, so a
   * caller listing rows can ask a single question instead of one per row.
   *
   * @param metadataType {@link Metadata} type
   * @param objectType the objects' type identifier, like ACTIVITY, COMMENT, NOTE, FILE
   * @param objectIds the objects' technical identifiers
   * @return {@link List} of linked {@link MetadataItem} across all the given objects,
   *         each carrying the objectId it belongs to
   */
  List<MetadataItem> getMetadataItemsByMetadataTypeAndObjectIds(String metadataType,
                                                                String objectType,
                                                                List<String> objectIds);

  /**
   * Retrieves the list of Metadata items attached to a given {@link Metadata}
   * type and an object identified by its name and identifier
   *
   * @param metadataType {@link Metadata} type
   * @param objectType {@link MetadataObject} type identifier like, ACTIVITY,
   *          COMMENT, NOTE, FILE ...)
   * @return {@link List} of linked {@link MetadataItem}
   */
  List<MetadataItem> getMetadataItemsByMetadataTypeAndObjectType(String metadataType, String objectType);

  /**
   * The objects of the given types attached to any {@link Metadata} of one type,
   * read in one query without loading any entity
   *
   * @param metadataType {@link Metadata} type
   * @param objectTypes {@link MetadataObject} types to read
   * @return {@link Map} keyed by metadata identifier of its objects, ordered by
   *         last modification date descending, without parent nor space identifier
   */
  default Map<Long, List<MetadataObject>> getMetadataObjectsByMetadataTypeAndObjectTypes(String metadataType,
                                                                                         List<String> objectTypes) {
    throw new UnsupportedOperationException();
  }

  /**
   * Retrieves the Metadata item attached to a given {@link Metadata} name, type
   * and {@link MetadataItem} object type
   *
   * @param metadataName {@link Metadata} name
   * @param metadataTypeName {@link Metadata} type name
   * @param objectType objectType {@link MetadataItem} objectType
   * @param offset offset of ids to retrieve
   * @param limit limit of ids to retrieve
   * @return {@link List} of linked {@link MetadataItem}
   */
  List<MetadataItem> getMetadataItemsByMetadataNameAndTypeAndObject(String metadataName,
                                                                    String metadataTypeName,
                                                                    String objectType,
                                                                    long offset,
                                                                    long limit);

  /**
   * Retrieves the Metadata item attached to a given {@link Metadata} name, type
   * and {@link MetadataItem} object type
   *
   * @param metadataName {@link Metadata} name
   * @param metadataTypeName {@link Metadata} type name
   * @param objectType {@link MetadataItem} objectType
   * @param objectId {@link MetadataItem} objectId
   * @param offset offset of ids to retrieve
   * @param limit limit of ids to retrieve
   * @return {@link List} of linked {@link MetadataItem}
   */
  List<MetadataItem> getMetadataItemsByMetadataNameAndTypeAndObject(String metadataName,
                                                                    String metadataTypeName,
                                                                    String objectType,
                                                                    String objectId,
                                                                    long offset,
                                                                    long limit);

  /**
   * Retrieves the Metadata item attached to a given {@link Metadata} name, type
   * and {@link MetadataItem} object type and {@link MetadataItem} space id
   *
   * @param metadataName {@link Metadata} name
   * @param metadataTypeName {@link Metadata} type name
   * @param objectType objectType {@link MetadataItem} objectType
   * @param spaceId spaceId {@link MetadataItem} spaceId
   * @param offset offset of ids to retrieve
   * @param limit limit of ids to retrieve
   * @return {@link List} of linked {@link MetadataItem}
   */
  default List<MetadataItem> getMetadataItemsByMetadataNameAndTypeAndObjectAndSpaceId(String metadataName,
                                                                                      String metadataTypeName,
                                                                                      String objectType,
                                                                                      long spaceId,
                                                                                      long offset,
                                                                                      long limit) {
    throw new UnsupportedOperationException();
  }

  /**
   * Retrieves the Metadata item attached to a given {@link Metadata} name, type
   * and {@link MetadataItem} space ids
   *
   * @param metadataName {@link Metadata} name
   * @param metadataTypeName {@link Metadata} type name
   * @param spaceIds spaceId {@link List} of {@link MetadataItem}
   * @param offset offset of ids to retrieve
   * @param limit limit of ids to retrieve
   * @return {@link List} of linked {@link MetadataItem}
   */
  default List<MetadataItem> getMetadataItemsByMetadataNameAndTypeAndSpaceIds(String metadataName,
                                                                              String metadataTypeName,
                                                                              List<Long> spaceIds,
                                                                              long offset,
                                                                              long limit) {
    throw new UnsupportedOperationException();
  }

  /**
   * Retrieves the Metadata item attached to a given {@link Metadata} name, type
   * and {@link MetadataItem} object type and {@link MetadataItem} space ids
   *
   * @param metadataName {@link Metadata} name
   * @param metadataTypeName {@link Metadata} type name
   * @param objectType objectType {@link MetadataItem} objectType
   * @param spaceIds spaceId {@link List} of {@link MetadataItem}
   * @param offset offset of ids to retrieve
   * @param limit limit of ids to retrieve
   * @return {@link List} of linked {@link MetadataItem}
   */
  default List<MetadataItem> getMetadataItemsByMetadataNameAndTypeAndObjectAndSpaceIds(String metadataName,
                                                                                       String metadataTypeName,
                                                                                       String objectType,
                                                                                       List<Long> spaceIds,
                                                                                       long offset,
                                                                                       long limit) {
    throw new UnsupportedOperationException();
  }

  /**
   * Retrieves the Metadata item attached to a given {@link Metadata} name,
   * type, {@link MetadataItem} object type and {@link MetadataItem} property
   *
   * @param metadataName {@link Metadata} name
   * @param metadataTypeName {@link Metadata} type name
   * @param objectType objectType {@link MetadataItem} objectType
   * @param propertyKey {@link MetadataItem} property key
   * @param propertyValue {@link MetadataItem} property value
   * @param offset offset of ids to retrieve
   * @param limit limit of ids to retrieve
   * @return {@link List} of linked {@link MetadataItem}
   */
  List<MetadataItem> getMetadataItemsByMetadataNameAndTypeAndObjectAndMetadataItemProperty(String metadataName,
                                                                                           String metadataTypeName,
                                                                                           String objectType,
                                                                                           String propertyKey,
                                                                                           String propertyValue,
                                                                                           long offset,
                                                                                           long limit);

  /**
   * Retrieves the Metadata item attached to a given {@link Metadata} type,
   * {@link MetadataItem} creatorId
   *
   * @param metadataTypeName {@link Metadata} type
   * @param creatorId {@link MetadataItem} creatorId
   * @param offset offset of ids to retrieve
   * @param limit limit of ids to retrieve
   * @return {@link List} of linked {@link MetadataItem}
   */
  List<MetadataItem> getMetadataItemsByMetadataTypeAndCreator(String metadataTypeName, long creatorId, long offset, long limit);

  /**
   * Count the size of metadata items to a given {@link Metadata} type,
   * {@link MetadataItem} creatorId
   *
   * @param metadataTypeName {@link Metadata} type
   * @param creatorId {@link MetadataItem} creatorId
   * @return integer
   */
  int countMetadataItemsByMetadataTypeAndCreator(String metadataTypeName, long creatorId);

  /**
   * Counts the {@link MetadataItem} of an object for a given {@link Metadata}
   * type, grouped by {@link Metadata} name
   *
   * @param metadataTypeName {@link Metadata} type
   * @param object {@link MetadataObject} to count the items of
   * @return {@link Map} of items count by {@link Metadata} name
   */
  Map<String, Long> countMetadataItemsByMetadataTypeAndObjectGroupedByMetadataName(String metadataTypeName,
                                                                                   MetadataObject object);

  /**
   * Retrieves the {@link MetadataItem} of an object for a given
   * {@link Metadata} type, restricted to a set of creators
   *
   * @param metadataTypeName {@link Metadata} type
   * @param object {@link MetadataObject} to retrieve the items of
   * @param creatorIds {@link MetadataItem} creator identity ids to filter on
   * @return {@link List} of {@link MetadataItem}
   */
  List<MetadataItem> getMetadataItemsByMetadataTypeAndObjectAndCreators(String metadataTypeName,
                                                                        MetadataObject object,
                                                                        List<Long> creatorIds);

  /**
   * Count the size of metadata items to a given {@link Metadata} type,
   * {@link MetadataItem} creatorId
   *
   * @param metadataTypeName {@link Metadata} type
   * @param objectType {@link MetadataItem} objectType
   * @param creatorId {@link MetadataItem} creatorId
   * @return integer
   */
  int countMetadataItemsByMetadataTypeAndObjectTypeAndCreator(String metadataTypeName, String objectType, long creatorId);

  /**
   * Count the size of Metadata items to a given {@link Metadata} type,
   * {@link MetadataItem} creatorId by a given {@link Space} identifier
   *
   * @param metadataTypeName {@link Metadata} type
   * @param creatorId {@link MetadataItem} creatorId
   * @param spaceId {@link Space} technical identifier
   * @return map of Metadata items grouped by objectId {@link MetadataObject}
   */
  Map<String, Long> countMetadataItemsByMetadataTypeAndAudienceId(String metadataTypeName, long creatorId, long spaceId);

  /**
   * Count the size of Metadata items to a given {@link Metadata} type,
   * creatorId {@link MetadataItem} by {@link Space} technical identifier
   *
   * @param metadataTypeName {@link Metadata} name
   * @param creatorId {@link MetadataItem} creatorId
   * @param spaceIds {@link Space} technical identifier
   * @return map of Metadata items grouped by space {@link MetadataObject}
   */
  Map<Long, Long> countMetadataItemsByMetadataTypeAndSpacesIdAndCreatorId(String metadataTypeName,
                                                                          long creatorId,
                                                                          List<Long> spaceIds);

  /**
   * Retrieves the list of Metadata items attached to a {@link MetadataKey} and
   * an object identified by its name and identifier
   * 
   * @param metadataKey {@link MetadataKey} that contains {@link MetadataType}
   *          name {@link Metadata} name and {@link Metadata} audience
   * @param object {@link MetadataObject} that defines an objectType (an object
   *          type identifier like, ACTIVITY, COMMENT, NOTE, FILE ...) and an
   *          objectId (the object technical identifier. In general we use here
   *          the DB identifier of the object).
   * @return {@link List} of linked {@link MetadataItem}
   */
  List<MetadataItem> getMetadataItemsByMetadataAndObject(MetadataKey metadataKey, MetadataObject object);

  /**
   * Retieves a list of object identifiers switch Metadata type, name and
   * objectType
   * 
   * @param metadataType {@link Metadata} type
   * @param metadataName {@link Metadata} name
   * @param objectType {@link MetadataItem} objectType
   * @param offset offset of ids to retrieve
   * @param limit limit of ids to retrieve
   * @return {@link List} of associated objects ordered by {@link MetadataItem}
   *         creationDate desc
   */
  List<String> getMetadataObjectIds(String metadataType, String metadataName, String objectType, long offset, long limit);

  /**
   * Registers a new {@link MetadataType}
   * 
   * @param metadataTypePlugin a {@link ComponentPlugin} defining
   *          {@link MetadataType} to register
   */
  void addMetadataTypePlugin(MetadataTypePlugin metadataTypePlugin);

  /**
   * Save a new {@link Metadata}
   *
   * @param metadataInitPlugin a {@link ComponentPlugin} defining
   *          {@link Metadata} to save
   */
  void addMetadataPlugin(MetadataInitPlugin metadataInitPlugin);

  /**
   * Retrieves a registered {@link MetadataTypePlugin} by name
   * 
   * @param name {@link MetadataType} name
   * @return {@link MetadataTypePlugin}
   */
  MetadataTypePlugin getMetadataTypePluginByName(String name);

  /**
   * Retrieves a registered {@link MetadataType} by name
   * 
   * @param name {@link MetadataType} name
   * @return {@link MetadataType}
   */
  MetadataType getMetadataTypeByName(String name);

  /**
   * @return {@link List} of Managed {@link MetadataType}
   */
  List<MetadataType> getMetadataTypes();

  /**
   * @param propertyKey {@link Metadata} property key
   * @param propertyValue {@link Metadata} property value
   * @param limit limit of results to retrieve
   * @return {@link List} of Managed {@link Metadata} by property
   */
  List<Metadata> getMetadatasByProperty(String propertyKey, String propertyValue, long limit);

  /**
   * @param propertyKey {@link Metadata} property key
   * @param propertyValue {@link Metadata} property value
   * @return count of found {@link Metadata}
   */
  long countMetadataIdsByProperty(String propertyKey, String propertyValue);

  /**
   * @param propertyKey {@link Metadata} property key
   * @param propertyValue {@link Metadata} property value
   * @param offset offset of results to retrieve
   * @param limit limit of results to retrieve
   * @return {@link List} of Managed {@link Metadata} by property
   */
  List<Long> getMetadataIdsByProperty(String propertyKey, String propertyValue, long offset, long limit);

  /**
   * @param metadataTypeName metadata name {@link Metadata} name
   * @param limit limit of results to retrieve
   * @return {@link List} of Managed {@link Metadata}
   */
  List<Metadata> getMetadatas(String metadataTypeName, long limit);

  /**
   * @param metadataTypeName metadata name {@link Metadata} name
   * @param offset offset of results to retrieve
   * @param limit limit of results to retrieve
   * @return {@link List} of Managed {@link Metadata}
   */
  List<Long> getMetadataIds(String metadataTypeName, int offset, int limit);

  /**
   * Deletes Metadata items for a given {@link MetadataItem} parentObjectId and
   * objectType. This is generally called when the associated parent object has
   * been removed (activity removed bu example, its comments metadata items has
   * to be deleted as well)
   * 
   * @param object {@link MetadataObject} that defines an objectType (an object
   *          type identifier like, ACTIVITY, COMMENT, NOTE, FILE ...) and a
   *          parentObjectId (the object technical identifier. In general we use
   *          here the DB identifier of the object).
   */
  void deleteMetadataItemsByParentObject(MetadataObject object);

  /**
   * deletes Metadata Items which creation date is before the signated date
   * 
   * @param metadataTypeName metadata name {@link Metadata} name
   * @param untilDate date in milliseconds
   * @return the number of deleted items
   */
  int deleteByMetadataItemsTypeAndUntilCreationDate(String metadataTypeName, long untilDate);

  /**
   * Retrieves a {@link Set} of {@link Metadata} name matching the given
   * {@link MetadataType} and {@link Set} of audience {@link Identity} ids
   * 
   * @param term Search query matching {@link Metadata} name
   * @param metadataTypeName {@link MetadataType} name
   * @param audienceIds {@link Set} of {@link Identity} identifiers
   * @param limit limit of results to retrieve
   * @return {@link List} of {@link Metadata} names
   */
  List<String> findMetadataNamesByAudiences(String term, String metadataTypeName, Set<Long> audienceIds, long limit);

  /**
   * Retrieves a {@link Set} of {@link Metadata} name matching the given
   * {@link MetadataType} and {@link Set} of audience {@link Identity} ids
   * 
   * @param term Search query matching {@link Metadata} name
   * @param metadataTypeName {@link MetadataType} name
   * @param creatorId {@link Identity} identifier of creator
   * @param limit limit of results to retrieve
   * @return {@link List} of {@link Metadata} names
   */
  List<String> findMetadataNamesByCreator(String term, String metadataTypeName, long creatorId, long limit);

  /**
   * Retrieves a {@link Set} of {@link Metadata} name matching the given
   * {@link MetadataType} and {@link Set} of audience {@link Identity} ids
   *
   * @param term Search query matching {@link Metadata} name
   * @param metadataTypeName {@link MetadataType} name
   * @param audienceIds {@link Set} of {@link Identity} identifiers
   * @param creatorId {@link Identity} identifier of creator
   * @param limit limit of results to retrieve
   * @return {@link List} of {@link Metadata} names
   */
  List<String> findMetadataNamesByUserAndQuery(String term,
                                               String metadataTypeName,
                                               Set<Long> audienceIds,
                                               long creatorId,
                                               long limit);

  /**
   * Retrieves Metadata items by {@link MetadataFilter}
   *
   * @param filter {@link MetadataFilter} metadata filter
   * @param offset offset of items to retrieve
   * @param limit limit of items to retrieve
   * @return {@link List} of linked {@link MetadataItem}}
   */
  default List<MetadataItem> getMetadataItemsByFilter(MetadataFilter filter, long offset, long limit) {
    throw new UnsupportedOperationException();
  }

  /**
   * @param filter {@link MetadataFilter} metadata filter
   * @return {@link MetadataItem} count
   */
  default Long countMetadataItemsByFilter(MetadataFilter filter) {
    throw new UnsupportedOperationException();
  }

  /**
   * Delete associated Metadata items to a {@link Metadata} identified by its
   * type/name
   * 
   * @param metadataTypeName {@link MetadataType} name
   * @param metadataName {@link Metadata} name
   */
  default void deleteMetadataItemsByMetadata(String metadataTypeName, String metadataName) {
    throw new UnsupportedOperationException();
  }

  /**
   * @param metadataKey {@link MetadataKey} that contains {@link MetadataType}
   *          name {@link Metadata} name and {@link Metadata} audience
   * @param offset offset of items to retrieve
   * @param limit limit of items to retrieve
   * @return {@link List} of {@link MetadataItem}
   */
  default List<MetadataItem> getMetadataItemsByMetadata(MetadataKey metadataKey, int offset, int limit) {
    throw new UnsupportedOperationException();
  }

  /**
   * Retrieves the list of Metadata items attached to a {@link Metadata}
   * identified by its technical identifier, filtered by a list of object
   * types, ordered by last modification date descending.
   *
   * @param metadataId {@link Metadata} technical identifier
   * @param objectTypes {@link List} of {@link MetadataItem} objectTypes
   * @param offset offset of items to retrieve
   * @param limit limit of items to retrieve
   * @return {@link List} of linked {@link MetadataItem}
   */
  default List<MetadataItem> getMetadataItemsByMetadataIdAndObjectTypes(long metadataId,
                                                                        List<String> objectTypes,
                                                                        int offset,
                                                                        int limit) {
    throw new UnsupportedOperationException();
  }

}
