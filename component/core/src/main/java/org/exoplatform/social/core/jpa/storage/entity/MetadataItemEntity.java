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
package org.exoplatform.social.core.jpa.storage.entity;

import java.io.Serializable;
import java.util.Date;
import java.util.Map;

import io.meeds.common.persistence.PortableSequence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.NamedNativeQuery;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.Table;

@Entity(name = "SocMetadataItemEntity")
@Table(name = "SOC_METADATA_ITEMS")
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByObject",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
        + " ORDER BY mi.createdDate DESC, mi.id DESC"
)
// The read above for several objects at once, within each object in the same order.
// The metadata and both collections of properties are fetched by the same statement,
// which would otherwise be followed by reads for each item and each metadata.
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByObjects",
    query = "SELECT mi FROM SocMetadataItemEntity mi"
        + " INNER JOIN FETCH mi.metadata m"
        + " LEFT JOIN FETCH m.properties"
        + " LEFT JOIN FETCH mi.properties"
        + " WHERE mi.objectType = :objectType AND"
        + " mi.objectId IN (:objectIds)"
        + " ORDER BY mi.objectId ASC, mi.createdDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByObjectExcludingType",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId AND"
        + " mi.metadata.type <> :metadataType"
        + " ORDER BY mi.createdDate DESC, mi.id DESC"
)
// The metadata and the properties of both are fetched by the query itself: the
// eager properties would otherwise cost one more statement per returned item,
// and one for the metadata
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataAndObjects",
    query = "SELECT mi FROM SocMetadataItemEntity mi"
        + " JOIN FETCH mi.metadata m"
        + " LEFT JOIN FETCH m.properties"
        + " LEFT JOIN FETCH mi.properties"
        + " WHERE mi.metadata.id = :metadataId AND"
        + " mi.objectType IN (:objectTypes) AND"
        + " mi.objectId IN (:objectIds)"
        + " ORDER BY mi.createdDate DESC, mi.id DESC"
)
// The same read for one object: Hibernate translates a query with a list
// parameter again at each execution, this one keeps its plan
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataAndSingleObject",
    query = "SELECT mi FROM SocMetadataItemEntity mi"
        + " JOIN FETCH mi.metadata m"
        + " LEFT JOIN FETCH m.properties"
        + " LEFT JOIN FETCH mi.properties"
        + " WHERE mi.metadata.id = :metadataId AND"
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
        + " ORDER BY mi.createdDate DESC, mi.id DESC"
)
// The items of one object under several metadatas, their properties fetched too
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataIdsAndSingleObject",
    query = "SELECT mi FROM SocMetadataItemEntity mi"
        + " JOIN FETCH mi.metadata"
        + " LEFT JOIN FETCH mi.properties"
        + " WHERE mi.metadata.id IN (:metadataIds) AND"
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
        + " ORDER BY mi.id ASC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.deleteMetadataItemsByIds",
    query = "DELETE FROM SocMetadataItemEntity mi WHERE mi.id IN (:ids)"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataNamesByObject",
    query = "SELECT mi.metadata.name FROM SocMetadataItemEntity mi WHERE "
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataAndObject",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.id = :metadataId AND"
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
        + " ORDER BY mi.id ASC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataTypeAndObject",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
        + " ORDER BY mi.id ASC"
)
// The same read for a page of objects at once. A caller listing rows and showing what
// each is filed under would otherwise ask getSortedMetadataItemsByMetadataTypeAndObject
// once per row, which is a query per message on a mail folder and per document on a drive.
// Grouped by object first, then ordered within an object exactly as that per-object query
// orders it - most recently touched first - so one object's slice of this result is the
// same list, in the same order, that asking for it alone would return.
// The metadata and both collections of properties are fetched by the same statement,
// which would otherwise be followed by reads for each item and each metadata.
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataTypeAndObjectIds",
    query = "SELECT mi FROM SocMetadataItemEntity mi"
        + " INNER JOIN FETCH mi.metadata m"
        + " LEFT JOIN FETCH m.properties"
        + " LEFT JOIN FETCH mi.properties"
        + " WHERE m.type = :metadataType AND"
        + " mi.objectType = :objectType AND"
        + " mi.objectId IN (:objectIds)"
        + " ORDER BY mi.objectId ASC,"
        + " COALESCE(mi.updatedDate, mi.createdDate) DESC,"
        + " mi.createdDate DESC, mi.id DESC"
)
// The query above for a single object, bound with "=": a query with a list parameter is
// translated to SQL again at each call, and a thumbnail lookup runs this at each request.
@NamedQuery(
    name = "SocMetadataItemEntity.fetchMetadataItemsByMetadataTypeAndObjectId",
    query = "SELECT mi FROM SocMetadataItemEntity mi"
        + " INNER JOIN FETCH mi.metadata m"
        + " LEFT JOIN FETCH m.properties"
        + " LEFT JOIN FETCH mi.properties"
        + " WHERE m.type = :metadataType AND"
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
        + " ORDER BY COALESCE(mi.updatedDate, mi.createdDate) DESC,"
        + " mi.createdDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getSortedMetadataItemsByMetadataTypeAndObject",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
        + " ORDER BY COALESCE(mi.updatedDate, mi.createdDate) DESC,"
        + " mi.createdDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataTypeAndObjectType",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.objectType = :objectType"
        + " ORDER BY COALESCE(mi.updatedDate, mi.createdDate) DESC,"
        + " mi.createdDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataIdAndObjectTypes",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.id = :metadataId AND"
        + " mi.objectType IN (:objectTypes)"
        + " ORDER BY COALESCE(mi.updatedDate, mi.createdDate) DESC,"
        + " mi.createdDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataObjectIds",
    query = "SELECT mi.objectId, mi.createdDate, mi.id FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.metadata.name = :metadataName AND"
        + " mi.objectType = :objectType"
        + " ORDER BY mi.createdDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.deleteMetadataItemsByObject",
    query = "DELETE FROM SocMetadataItemEntity mi WHERE "
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataTypeAndNameAndObject",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.metadata.name = :metadataName AND"
        + " mi.objectType = :objectType"
        + " ORDER BY mi.updatedDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataTypeAndNameAndObjectTypeAndId",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.metadata.name = :metadataName AND"
        + " mi.objectType = :objectType AND"
        + " mi.objectId = :objectId"
        + " ORDER BY mi.createdDate DESC, mi.id DESC"
)

@NamedQuery(
  name = "SocMetadataItemEntity.getMetadataItemsByMetadataTypeAndNameAndObjectAndSpaceIds",
  query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.metadata.name = :metadataName AND"
        + " mi.objectType = :objectType AND"
        + " mi.spaceId IN (:spaceIds)"
        + " ORDER BY mi.createdDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataNameAndTypeAndSpaceIds",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.metadata.name = :metadataName AND"
        + " mi.spaceId IN (:spaceIds)"
        + " ORDER BY mi.createdDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataTypeAndCreator",
    query = "SELECT mi FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.creatorId = :creatorId"
        + " ORDER BY mi.updatedDate DESC, mi.id DESC"
)
@NamedQuery(
    name = "SocMetadataItemEntity.countMetadataItemsByMetadataTypeAndObjectTypeAndCreator",
    query = "SELECT count(mi.id) FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.objectType = :objectType AND"
        + " mi.creatorId = :creatorId"
)
@NamedQuery(
    name = "SocMetadataItemEntity.countMetadataItemsByMetadataTypeAndCreator",
    query = "SELECT count(mi.id) FROM SocMetadataItemEntity mi WHERE "
        + " mi.metadata.type = :metadataType AND"
        + " mi.creatorId = :creatorId"
)
@NamedQuery(
    name = "SocMetadataItemEntity.deleteMetadataItemsByParentObject",
    query = "DELETE FROM SocMetadataItemEntity mi WHERE "
        + " mi.objectType = :objectType AND"
        + " mi.parentObjectId = :parentObjectId"
)
@NamedQuery(
    name = "SocMetadataItemEntity.deleteMetadataItemById",
    query = "DELETE FROM SocMetadataItemEntity mi WHERE "
        + " mi.id = :id"
)
@NamedQuery(
    name = "SocMetadataItemEntity.deleteMetadataItemsBySpaceId",
    query = "DELETE FROM SocMetadataItemEntity mi WHERE "
        + " mi.spaceId = :spaceId"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataBySpaceIdAndAudienceId",
    query = "SELECT mi FROM SocMetadataItemEntity mi "
        + " WHERE mi.spaceId = :spaceId"
        + " AND mi.metadata.audienceId = :audienceId"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByTypeAndSpaceIdAndCreatorId",
    query = "SELECT mi FROM SocMetadataItemEntity mi "
        + " WHERE mi.metadata.type = :metadataType"
        + " AND mi.creatorId = :creatorId"
        + " AND mi.spaceId = :spaceId"
)
// The columns of the items alone: their properties aren't read
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemRowsByMetadataIdAndCreatorId",
    query = "SELECT mi.id, mi.objectType, mi.objectId, mi.parentObjectId, mi.spaceId, mi.createdDate, mi.updatedDate"
        + " FROM SocMetadataItemEntity mi"
        + " WHERE mi.metadata.id = :metadataId"
        + " AND mi.creatorId = :creatorId"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemRowsByMetadataIdAndSpaceIdAndCreatorId",
    query = "SELECT mi.id, mi.objectType, mi.objectId, mi.parentObjectId, mi.spaceId, mi.createdDate, mi.updatedDate"
        + " FROM SocMetadataItemEntity mi"
        + " WHERE mi.metadata.id = :metadataId"
        + " AND mi.spaceId = :spaceId"
        + " AND mi.creatorId = :creatorId"
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMinMaxIdByMetadataItemsTypeAndUntilCreationDate",
    query = """
      SELECT MIN(item.id),MAX(item.id) FROM SocMetadataItemEntity item
      INNER JOIN item.metadata sm
      ON sm.type = :metadataType
      WHERE item.createdDate < :createdDate
    """
)
@NamedQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadata",
    query = """
  SELECT item FROM SocMetadataItemEntity item
  WHERE item.metadata.id IN
  (
    SELECT DISTINCT(m.id)
    FROM SocMetadataEntity m
    WHERE m.type = :metadataType
    AND m.name = :metadataName
  )
    """
)
@NamedQuery(
    name = "SocMetadataItemEntity.deleteMetadataItemsByMetadata",
    query = """
  DELETE FROM SocMetadataItemEntity item
  WHERE item.metadata.id IN
  (
    SELECT DISTINCT(m.id)
    FROM SocMetadataEntity m
    WHERE m.type = :metadataType
    AND m.name = :metadataName
  )
"""
)
@NamedQuery(
    name = "SocMetadataItemEntity.deleteByMetadataItemsTypeAndUntilCreationDate",
    query = """
      DELETE FROM SocMetadataItemEntity item
      WHERE item.id < :maxId
      AND item.id > :minId
      AND item.metadata.id IN
          (
           SELECT DISTINCT(m.id)
           FROM SocMetadataEntity m
           WHERE m.type = :metadataType
          )
    """
)
@NamedQuery(
    name = "SocMetadataItemEntity.countMetadataItemsByMetadataTypeAndSpacesIdAndCreatorId",
    query = "SELECT item.spaceId, COUNT(DISTINCT item.id) FROM SocMetadataItemEntity item "
        + " INNER JOIN item.metadata sm"
        + " ON sm.type = :metadataType "
        + " AND sm.audienceId = :audienceId "
        + " WHERE item.spaceId IN (:spaceIds) "
        + " GROUP BY item.spaceId"
)
@NamedNativeQuery(
    name = "SocMetadataItemEntity.countMetadataItemsByMetadataTypeAndAudienceId",
    query = "SELECT item.object_type, COUNT(DISTINCT item.metadata_item_id) FROM SOC_METADATA_ITEMS item "
        + " INNER JOIN SOC_METADATAS sm"
        + " ON item.metadata_id = sm.metadata_id "
        + " AND sm.type = :metadataType "
        + " WHERE item.creator_id = :creatorId"
        + " AND item.space_id = :spaceId"
        + " GROUP BY item.object_type"
)
@NamedNativeQuery(
    name = "SocMetadataItemEntity.getMetadataItemsByMetadataNameAndTypeAndObjectAndMetadataItemProperty",
    query = "SELECT DISTINCT sm.*  FROM SOC_METADATA_ITEMS sm"
        + " INNER JOIN SOC_METADATAS sm_"
        + " ON sm.metadata_id = sm_.metadata_id "
        + " AND sm_.type = :metadataType "
        + " AND sm_.name = :metadataName "
        + " INNER JOIN SOC_METADATA_ITEMS_PROPERTIES sm_prop "
        + " ON sm.metadata_item_id = sm_prop.metadata_item_id "
        + " AND sm_prop.name = :propertyKey "
        + " AND sm_prop.value =  :propertyValue "
        + " WHERE sm.object_type = :objectType "
        + " ORDER BY sm.created_date DESC, sm.metadata_id DESC",
    resultClass = MetadataItemEntity.class
)
public class MetadataItemEntity implements Serializable {

  private static final long   serialVersionUID = 5011906982712067379L;

  @Id
  @PortableSequence(name = "SEQ_SOC_METADATA_ITEM_ID")
  @Column(name = "METADATA_ITEM_ID")
  private Long                id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "METADATA_ID", nullable = false)
  private MetadataEntity      metadata;

  @Column(name = "OBJECT_TYPE", nullable = false)
  private String              objectType;

  @Column(name = "OBJECT_ID", nullable = false)
  private String              objectId;

  @Column(name = "PARENT_OBJECT_ID")
  private String              parentObjectId;

  @Column(name = "CREATOR_ID", nullable = false)
  private long                creatorId;

  @Column(name = "SPACE_ID", nullable = false)
  private long                spaceId;

  @Column(name = "CREATED_DATE", nullable = false)
  private Date                createdDate;

  @Column(name = "UPDATED_DATE", nullable = false)
  private Date                updatedDate;

  @ElementCollection(fetch = FetchType.EAGER)
  @MapKeyColumn(name = "NAME")
  @Column(name = "VALUE")
  @CollectionTable(name = "SOC_METADATA_ITEMS_PROPERTIES", joinColumns = { @JoinColumn(name = "METADATA_ITEM_ID") })
  private Map<String, String> properties;

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public MetadataEntity getMetadata() {
    return metadata;
  }

  public void setMetadata(MetadataEntity metadata) {
    this.metadata = metadata;
  }

  public String getObjectType() {
    return objectType;
  }

  public void setObjectType(String objectType) {
    this.objectType = objectType;
  }

  public String getObjectId() {
    return objectId;
  }

  public void setObjectId(String objectId) {
    this.objectId = objectId;
  }

  public String getParentObjectId() {
    return parentObjectId;
  }

  public void setParentObjectId(String parentObjectId) {
    this.parentObjectId = parentObjectId;
  }

  public long getCreatorId() {
    return creatorId;
  }

  public void setCreatorId(long creatorId) {
    this.creatorId = creatorId;
  }

  public long getSpaceId() {
    return spaceId;
  }

  public void setSpaceId(long spaceId) {
    this.spaceId = spaceId;
  }

  public Date getCreatedDate() {
    return createdDate;
  }

  public void setCreatedDate(Date createdDate) {
    this.createdDate = createdDate;
  }

  public Date getUpdatedDate() {
    return updatedDate;
  }

  public void setUpdatedDate(Date updatedDate) {
    this.updatedDate = updatedDate;
  }

  public Map<String, String> getProperties() {
    return properties;
  }

  public void setProperties(Map<String, String> properties) {
    this.properties = properties;
  }

}
