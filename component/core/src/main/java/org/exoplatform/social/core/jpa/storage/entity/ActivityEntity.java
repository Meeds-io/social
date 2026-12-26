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
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.DynamicUpdate;
import org.json.JSONObject;

import io.meeds.common.persistence.PortableSequence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.NamedQueries;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Created by bdechateauvieux on 3/24/15.
 */
@Entity(name = "SocActivity")
@DynamicUpdate
@Table(name = "SOC_ACTIVITIES")
@NamedQueries({
        @NamedQuery(
                name = "getActivityByComment",
                query = "select a from SocActivity a join a.comments Comment where Comment.id = :COMMENT_ID"
        ),
        @NamedQuery(name = "SocActivity.migratePosterId", query = "UPDATE SocActivity a SET a.posterId = :newId WHERE a.posterId = :oldId"),
        @NamedQuery(name = "SocActivity.migrateOwnerId", query = "UPDATE SocActivity a SET a.ownerId = :newId WHERE a.ownerId = :oldId"),
        @NamedQuery(name = "SocActivity.getScheduledActivityIds",
                query = "SELECT a.id FROM SocActivity a WHERE a.publicationStartTime IS NOT NULL AND a.publicationStartTime <= :dueTime ORDER BY a.publicationStartTime ASC"),
        @NamedQuery(name = "SocActivity.publishScheduledActivity",
                query = "UPDATE SocActivity a SET a.hidden = false, a.publicationStartTime = NULL, a.posted = :publishTime, a.updatedDate = :publishTime"
                    + " WHERE a.id = :activityId AND a.publicationStartTime IS NOT NULL"),

        @NamedQuery(name = "SocActivity.getAllActivities", query = "SELECT a FROM SocActivity a WHERE a.isComment = false AND a.parent IS NULL"),
        @NamedQuery(name = "SocActivity.findCommentsOfActivity", query = "SELECT a FROM SocActivity a WHERE a.parent.id = :activityId ORDER BY a.posted ASC, a.id ASC"),
        @NamedQuery(name = "SocActivity.findLastCommentsOfActivity", query = "SELECT a FROM SocActivity a WHERE a.parent.id = :activityId ORDER BY a.posted DESC, a.id DESC"),
        @NamedQuery(name = "SocActivity.findCommentKeysOfActivity",
                query = "SELECT a.parent.id, a.id, a.posted FROM SocActivity a WHERE a.parent.id = :activityId ORDER BY a.posted ASC, a.id ASC"),
        @NamedQuery(name = "SocActivity.findLastCommentKeysOfActivity",
                query = "SELECT a.parent.id, a.id, a.posted FROM SocActivity a WHERE a.parent.id = :activityId ORDER BY a.posted DESC, a.id DESC"),
        @NamedQuery(name = "SocActivity.findCommentKeysOfActivities",
                query = "SELECT a.parent.id, a.id, a.posted FROM SocActivity a WHERE a.parent.id IN (:ids) ORDER BY a.posted ASC, a.id ASC"),
        @NamedQuery(name = "SocActivity.findActivities", query = "SELECT a FROM SocActivity a LEFT JOIN FETCH a.parent WHERE a.id IN (:ids)"),
        @NamedQuery(name = "SocActivity.findCommentsOfActivities", query = "SELECT a FROM SocActivity a "
            + " WHERE a.parent.id IN (:ids) "
            + " ORDER BY a.posted ASC"),
        @NamedQuery(name = "SocActivity.findSubCommentKeysOfComment", query = "SELECT a.parent.id, a.id, a.posterId FROM SocActivity a "
            + " WHERE a.parent.id = :commentId "
            + " ORDER BY a.posted ASC, a.id ASC"),
        @NamedQuery(name = "SocActivity.findSubCommentKeysOfComments", query = "SELECT a.parent.id, a.id, a.posterId FROM SocActivity a "
            + " WHERE a.parent.id IN (:ids) "
            + " ORDER BY a.posted ASC, a.id ASC"),
        // Both conditions are on the row of the parent, for the comments to be read through the index of PARENT_ID
        @NamedQuery(name = "SocActivity.findCommentAndSubCommentKeysOfActivity",
            query = "SELECT a.id, a.posterId, p.id FROM SocActivity a "
                + " JOIN a.parent p WHERE p.id = :activityId OR p.parent.id = :activityId ORDER BY a.posted ASC, a.id ASC"),
        @NamedQuery(name = "SocActivity.numberCommentsOfActivity", query = "SELECT count(distinct a.id) FROM SocActivity a WHERE a.parent.id = :activityId"),
        @NamedQuery(name = "SocActivity.numberCommentsAndSubCommentsOfActivity", query = "SELECT count(distinct a.id) FROM SocActivity a "
            + " JOIN a.parent p WHERE p.id = :activityId OR p.parent.id = :activityId"),
        @NamedQuery(name = "SocActivity.findNewerCommentsOfActivity",
                query = "SELECT a FROM SocActivity a WHERE a.parent.id = :activityId AND a.posted > :sinceTime ORDER BY a.updatedDate ASC"),
        @NamedQuery(name = "SocActivity.findOlderCommentsOfActivity",
                query = "SELECT a FROM SocActivity a WHERE a.parent.id = :activityId AND a.posted < :sinceTime ORDER BY a.updatedDate DESC"),
        @NamedQuery(name = "SocActivity.getParentActivity",
                query = "SELECT a FROM SocActivity a INNER JOIN a.comments c WHERE c.id = :commentId"),
        @NamedQuery(name = "SocActivity.getNumberOfActivitesOnActivityFeedNoConnections",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.ownerId in (:owners) AND "
                    + " item.activity.hidden = false "),
        @NamedQuery(name = "SocActivity.getNumberOfActivitesOnActivityFeed",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " ( item.ownerId in (:owners) OR "
                    + "   ( item.ownerId in (:connections) AND item.streamType = :connStreamType ) "
                    + " ) "),
        @NamedQuery(name = "ActivityEntity.getActivityCategoryIds", query = """
              SELECT DISTINCT c.categoryId FROM SocActivity a
              INNER JOIN a.categories c
              WHERE a.ownerId IN (:owners)
            """),
        @NamedQuery(name = "ActivityEntity.getActivityCategoryIdsBySpaceId", query = """
              SELECT DISTINCT c.categoryId FROM SocActivity a
              INNER JOIN a.streamItems item
              ON item.ownerId = :spaceIdentityId
              AND item.streamType = :streamType
              INNER JOIN a.categories c
            """),
        @NamedQuery(name = "SocActivity.getActivityIdsByOwner",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " item.ownerId = :owner "
                    + " ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getSpacesActivityIds",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                        + " item.activity.hidden = false AND "
                        + " item.ownerId in (:owners) "
                        + " AND item.streamType = :streamType ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getNumberOfActivitiesByPoster",
                query = "SELECT count(distinct a.id) FROM SocActivity a WHERE "
                    + " a.posterId = :owner AND "
                    + " a.type in (:types) "),
        @NamedQuery(name = "SocActivity.getNumberOfActivitiesByPosterNoTypes",
                query = "SELECT count(distinct a.id) FROM SocActivity a WHERE "
                    + " a.posterId = :owner "),
        @NamedQuery(name = "SocActivity.getActivitiesByPoster",
                query = "SELECT distinct a.id, a.updatedDate FROM SocActivity a WHERE "
                    + " a.posterId = :owner "
                    + " AND a.type in (:types) "
                    + " ORDER BY a.updatedDate DESC"),
        @NamedQuery(name = "SocActivity.getActivitiesByPosterNoTypes",
                query = "SELECT distinct a.id, a.updatedDate FROM SocActivity a WHERE "
                    + " a.posterId = :owner "
                    + " ORDER BY a.updatedDate DESC"),
        @NamedQuery(name = "SocActivity.getActivityIdsOfConnections",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " item.activity.ownerId in (:connections) AND "
                    + " item.streamType = :connStreamType"
                    + " ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.numberOfActivitiesOfConnections",
                query = "SELECT distinct count(item.activity.id) FROM SocStreamItem item WHERE "
                  + " item.activity.hidden = false AND "
                  + " item.activity.ownerId in (:connections) AND "
                  + " item.streamType = :connStreamType"),
        @NamedQuery(name = "SocActivity.getNumberOfActivitiesByOwner",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " item.ownerId = :owner "),
        @NamedQuery(name = "SocActivity.getActivityByOwner",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " item.ownerId IN (:owners) "
                    + " ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getOlderActivityByOwner",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate < :sinceTime AND "
                    + " item.ownerId in (:owners) "
                    + " ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getNumberOfOlderActivityByOwner",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate < :sinceTime AND "
                    + " item.ownerId = :owner "),
        @NamedQuery(name = "SocActivity.getNewerActivityByOwner",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate > :sinceTime AND "
                    + " item.ownerId in (:owners) "
                    + " ORDER BY updatedDate ASC"),
        @NamedQuery(name = "SocActivity.getNumberOfNewerActivityByOwner",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate > :sinceTime AND "
                    + " item.ownerId = :owner "),
        @NamedQuery(name = "SocActivity.getActivityByOwnerAndProviderId",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " item.activity.providerId = :providerId AND "
                    + " item.ownerId in (:owners) "
                    + " ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getActivityIdsFeedNoConnections",
                query = "SELECT distinct item.activity.id as activityId, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " item.ownerId in (:owners) "
                    + " AND item.streamType in (:streamTypes) ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getActivityIdsFeed",
                query = "SELECT distinct item.activity.id as activityId, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " ( (item.ownerId in (:owners) AND item.streamType in (:streamTypes)) OR "
                    + "   (item.ownerId in (:connections) AND item.streamType = :streamType)"
                    + " ) ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getActivityFeedNoConnections",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " item.ownerId in (:owners) "
                    + " ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getActivityFeed",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " ( item.ownerId in (:owners) OR "
                    + "   ( item.ownerId in (:connections) AND item.streamType = :connStreamType ) "
                    + " ) ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getNumberOfNewerOnActivityFeedNoConnections",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate > :sinceTime AND "
                    + " item.ownerId in (:owners)"),
        @NamedQuery(name = "SocActivity.getNumberOfNewerOnActivityFeed",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate > :sinceTime AND "
                    + " ( item.ownerId in (:owners) OR "
                    + "   ( item.ownerId in (:connections) AND item.streamType = :connStreamType ) "
                    + " ) "),
        @NamedQuery(name = "SocActivity.getNewerActivityFeedNoConnections",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate > :sinceTime AND "
                    + " item.ownerId in (:owners) ORDER BY updatedDate ASC"),
        @NamedQuery(name = "SocActivity.getNewerActivityFeed",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate > :sinceTime AND "
                    + " ( item.ownerId in (:owners) OR "
                    + "   ( item.ownerId in (:connections) AND item.streamType = :connStreamType ) "
                    + " ) ORDER BY updatedDate ASC"),
        @NamedQuery(name = "SocActivity.getNumberOfOlderOnActivityFeedNoConnections",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate < :sinceTime AND "
                    + " item.ownerId in (:owners)"),
        @NamedQuery(name = "SocActivity.getNumberOfOlderOnActivityFeed",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate < :sinceTime AND "
                    + " ( item.ownerId in (:owners) OR "
                    + "   ( item.ownerId in (:connections) AND item.streamType = :connStreamType ) "
                    + " ) "),
        @NamedQuery(name = "SocActivity.getOlderActivityFeedNoConnections",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate < :sinceTime AND "
                    + " item.ownerId in (:owners) ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getOlderActivityFeed",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate < :sinceTime AND "
                    + " ( item.ownerId in (:owners) OR "
                    + "   ( item.ownerId in (:connections) AND item.streamType = :connStreamType ) "
                    + " ) ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getActivityOfConnection",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " item.ownerId in (:connections) AND "
                    + " item.streamType = :connStreamType "
                    + " ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.getNumberOfNewerOnActivitiesOfConnections",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate > :sinceTime AND "
                    + " item.ownerId in (:connections) AND "
                    + " item.streamType = :connStreamType "),
        @NamedQuery(name = "SocActivity.getNewerActivityOfConnection",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate > :sinceTime AND "
                    + " item.ownerId in (:connections) AND "
                    + " item.streamType = :connStreamType "
                    + " ORDER BY updatedDate ASC"),
        @NamedQuery(name = "SocActivity.getNumberOfOlderOnActivitiesOfConnections",
                query = "SELECT count(distinct item.activity.id) FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate < :sinceTime AND "
                    + " item.ownerId in (:connections) AND "
                    + " item.streamType = :connStreamType "),
        @NamedQuery(name = "SocActivity.getOlderActivityOfConnection",
                query = "SELECT distinct item.activity.id, item.updatedDate as updatedDate FROM SocStreamItem item WHERE "
                    + " item.activity.hidden = false AND "
                    + " updatedDate < :sinceTime AND "
                    + " item.ownerId in (:connections) AND "
                    + " item.streamType = :connStreamType "
                    + " ORDER BY updatedDate DESC NULLS LAST"),
        @NamedQuery(name = "SocActivity.deleteActivityByOwner",
                query = "DELETE FROM SocActivity a WHERE a.ownerId = :ownerId ")
})
public class ActivityEntity implements Serializable {

  private static final long serialVersionUID = -1489894321243127979L;

  @Id
  @PortableSequence(name = "SEQ_SOC_ACTIVITIES_ID")
  @Column(name="ACTIVITY_ID")
  private Long id;

    @Column(name="TITLE", nullable = false)
  private String title;

  /** */
  @Column(name="TYPE")
  private String type;

  /** */
  @Column(name="TITLE_ID")
  private String titleId;

  /** */
  @Column(name="POSTED", nullable = false)
  protected Long posted;

  /** */
  @Column(name="UPDATED_DATE", nullable = false)
  private Long updatedDate;

  /** */
  @Column(name="POSTER_ID")
  private String posterId;// creator

  /** */
  @Column(name="OWNER_ID")
  private String ownerId;// owner of stream

  /** */
  @Column(name="PERMALINK")
  private String permaLink;

  /** */
  @Column(name="APP_ID")
  private String appId;

  /** */
  @Column(name="EXTERNAL_ID")
  private String externalId;

  /** */
  @Column(name="LOCKED", nullable = false)
  private Boolean locked = false;

  /** */
  @Column(name="HIDDEN", nullable = false)
  private Boolean hidden = false;

  @Column(name="BODY", length = 2000)
  private String body;

  @Column(name = "PINNED")
  private Boolean pinned;

  @Column(name = "PIN_DATE")
  private Date pinDate;

  @Column(name = "PIN_AUTHOR_ID")
  private Long pinAuthorId;

  /** Publication time of a scheduled activity; non-null means not yet published */
  @Getter
  @Setter
  @Column(name = "PUBLICATION_START_TIME")
  private Long publicationStartTime;


  @ElementCollection
  @CollectionTable(
    name = "SOC_ACTIVITY_LIKERS",
    joinColumns=@JoinColumn(name = "ACTIVITY_ID")
  )
  @OrderBy("createdDate desc")
  @BatchSize(size = 100)
  private List<LikerEntity> likers = new ArrayList<>();

  @ElementCollection
  @JoinTable(
    name = "SOC_ACTIVITY_TEMPLATE_PARAMS",
    joinColumns=@JoinColumn(name = "ACTIVITY_ID")
  )
  @MapKeyColumn(name="TEMPLATE_PARAM_KEY")
  @Column(name="TEMPLATE_PARAM_VALUE")
  @BatchSize(size = 100)
  private Map<String, String> templateParams = new LinkedHashMap<String, String>();

  @Column(name = "IS_COMMENT")
  private boolean isComment = false;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "PARENT_ID", nullable = true)
  private ActivityEntity parent;

  @OneToMany(cascade = {CascadeType.REMOVE}, orphanRemoval=true, mappedBy="parent", fetch=FetchType.LAZY)
  private List<ActivityEntity> comments;

  @OneToMany(cascade=CascadeType.ALL, orphanRemoval=true, mappedBy="activity", fetch=FetchType.LAZY)
  @BatchSize(size = 100)
  private Set<MentionEntity> mentions;

  /** */
  @Column(name="PROVIDER_ID")
  private String providerId;
  
  /** */
  @OneToMany(cascade=CascadeType.ALL, orphanRemoval=true, mappedBy="activity", fetch=FetchType.LAZY)
  private List<StreamItemEntity> streamItems;

  @Getter
  @Setter
  @ElementCollection
  @CollectionTable(name = "SOC_ACTIVITY_CATEGORIES", joinColumns = @JoinColumn(name = "ACTIVITY_ID"))
  @OrderBy("createdDate asc")
  @BatchSize(size = 100)
  private List<ActivityCategoryEntity> categories       = new ArrayList<>();                  // NOSONAR

  /** */
  public ActivityEntity() {
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getTitle() {
    return title;
  }
  public void setTitle(String title) {
    this.title = title;
  }
  public String getType() {
    return type;
  }
  public void setType(String type) {
    this.type = type;
  }
  public String getTitleId() {
    return titleId;
  }
  public void setTitleId(String titleId) {
    this.titleId = titleId;
  }
  public Date getPosted() {
    return (posted != null && posted > 0) ? new Date(posted) : null;
  }
  public void setPosted(Date posted) {
    this.posted = (posted != null ? posted.getTime() : 0);
  }
  public Date getUpdatedDate() {
    return updatedDate != null && updatedDate > 0 ? new Date(updatedDate) : null;
  }
  public void setUpdatedDate(Date updatedDate) {
    this.updatedDate = (updatedDate != null ? updatedDate.getTime() : 0);
  }
  public String getPosterId() {
    return posterId;
  }
  public void setPosterId(String posterId) {
    this.posterId = posterId;
  }
  public String getOwnerId() {
    return ownerId;
  }
  public void setOwnerId(String ownerId) {
    this.ownerId = ownerId;
  }
  public String getPermaLink() {
    return permaLink;
  }
  public void setPermaLink(String permaLink) {
    this.permaLink = permaLink;
  }
  public String getAppId() {
    return appId;
  }
  public void setAppId(String appId) {
    this.appId = appId;
  }
  public String getExternalId() {
    return externalId;
  }
  public void setExternalId(String externalId) {
    this.externalId = externalId;
  }
  public Boolean getLocked() {
    return locked;
  }
  public void setLocked(Boolean locked) {
    this.locked = locked;
  }
  public Boolean getHidden() {
    return hidden;
  }
  public void setHidden(Boolean hidden) {
    this.hidden = hidden;
  }
  public String getBody() {
    return body;
  }
  public void setBody(String body) {
    this.body = body;
  }

  public Boolean getPinned() {
    return pinned;
  }

  public void setPinned(Boolean pinned) {
    this.pinned = pinned;
  }

  public Date getPinDate() {
    return pinDate;
  }

  public void setPinDate(Date pinDate) {
    this.pinDate = pinDate;
  }

  public Long getPinAuthorId() {
    return pinAuthorId;
  }

  public void setPinAuthorId(Long pinAuthorId) {
    this.pinAuthorId = pinAuthorId;
  }

  public void addLiker(String likerId) {
    LikerEntity liker = new LikerEntity(likerId);
    if (!this.likers.contains(liker)) {
      this.likers.add(0,liker);
    }
  }

  public List<LikerEntity> getLikers() {
    return likers;
  }

  public Set<String> getLikerIds() {
    Set<String> ids = new LinkedHashSet<>();
    for (LikerEntity liker : likers) {
      ids.add(liker.getLikerId());      
    }
    return ids;
  }

  public void setLikerIds(Set<String> likerIds) {
    if (likerIds == null || likerIds.isEmpty()) {
      this.likers.clear();
    } else {
      //clean
      Iterator<LikerEntity> itor = likers.iterator();
      while (itor.hasNext()) {
        LikerEntity liker = itor.next();
        if (!likerIds.contains(liker.getLikerId())) {
          itor.remove();
        }
      }
      //add new
      for (String id : likerIds) {        
        addLiker(id);
      }
    }
  }

  public Set<String> getMentionerIds() {
    Set<String> result = new HashSet<String>();
    if (this.mentions!=null) {
      for (MentionEntity mention : this.mentions) {
        result.add(mention.getMentionId());
      }
    }
    return result;
  }

  public void setMentionerIds(Set<String> mentionerIds) {
    if (this.mentions==null) {
      this.mentions = new HashSet<>();
    }

    Set<String> mentionToAdd = new HashSet<>(mentionerIds);
    Set<MentionEntity> mentioned = new HashSet<>(this.mentions);
    for (MentionEntity m : mentioned) {
      if (!mentionerIds.contains(m.getMentionId())) {
        this.mentions.remove(m);
      } else {
        mentionToAdd.remove(m.getMentionId());
      }
    }

    for (String mentionerId : mentionToAdd) {
      addMention(mentionerId);
    }
  }

  private void addMention(String mentionerId) {
    if (this.mentions==null) {
      this.mentions = new HashSet<>();
    }
    MentionEntity mention = new MentionEntity();
    mention.setMentionId(mentionerId);
    mention.setActivity(this);
    this.mentions.add(mention);
  }

  public Map<String, String> getTemplateParams() {
    return templateParams;
  }

  public void setTemplateParams(Map<String, String> templateParams) {
    this.templateParams = templateParams;
  }

  public List<ActivityEntity> getComments() {
    return comments;
  }

  public void setComments(List<ActivityEntity> comments) {
    this.comments = comments;
  }

  /**
   * Adds the comment item entity to this activity
   * @param comment - the comment entity
   */
  public void addComment(ActivityEntity comment) {
    if (this.comments == null) {
      this.comments = new ArrayList<>();
    }
    comment.setParent(this);
    this.comments.add(comment);
  }

  public ActivityEntity getParent() {
    return parent;
  }

  public void setParent(ActivityEntity parent) {
    this.parent = parent;
  }

  public boolean isComment() {
    return isComment;
  }

  public void setComment(boolean comment) {
    isComment = comment;
  }

  public List<StreamItemEntity> getStreamItems() {
    return streamItems;
  }

  public void setStreamItems(List<StreamItemEntity> streamItems) {
    this.streamItems = streamItems;
  }

  /**
   * Adds the stream item entity to this activity
   * @param item the stream item
   */
  public void addStreamItem(StreamItemEntity item) {
    if (this.streamItems == null) {
      this.streamItems = new ArrayList<StreamItemEntity>();
    }
    item.setActivity(this);
    this.streamItems.add(item);
  }
  
  public void removeStreamItem(StreamItemEntity item) {
    for (StreamItemEntity it : this.getStreamItems()) {
      if (it.getOwnerId().equals(item.getOwnerId()) && it.getStreamType().equals(item.getStreamType())) {
        this.streamItems.remove(it);
        break;
      }
    }
  }

  public String getProviderId() {
    return providerId;
  }
  
  public void setProviderId(String providerId) {
    this.providerId = providerId;
  }

  public List<Long> getCategoryIds() {
    return getCategories().stream().map(ActivityCategoryEntity::getCategoryId).toList();
  }

  public void setCategoryIds(List<Long> categoryIds) {
    if (categoryIds == null || categoryIds.isEmpty()) {
      this.getCategories().clear();
    } else {
      // clean
      Iterator<ActivityCategoryEntity> iterator = getCategories().iterator();
      while (iterator.hasNext()) {
        ActivityCategoryEntity category = iterator.next();
        if (!categoryIds.contains(category.getCategoryId())) {
          iterator.remove();
        }
      }
      // add new
      for (Long categoryId : categoryIds) {
        addCategory(categoryId);
      }
    }
  }

  public void addCategory(long categoryId) {
    ActivityCategoryEntity category = new ActivityCategoryEntity(categoryId);
    if (!this.categories.contains(category)) {
      this.categories.add(0, category);
    }
  }

  @Override
  public String toString() {
    return new JSONObject(this).toString();
  }
}
