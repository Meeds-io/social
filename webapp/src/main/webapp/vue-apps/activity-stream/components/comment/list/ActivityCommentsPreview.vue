<template>
  <div>
    <v-progress-linear
      v-if="loading"
      color="primary"
      height="2"
      indeterminate />
    <activity-comments
      v-if="displayComments"
      :activity="activity"
      :comments="comments"
      :comment-types="commentTypes"
      :comment-actions="commentActions"
      :class="parentCommentClass"
      @comment-created="retrieveLastComment"
      @comment-deleted="retrieveLastComment"
      @comment-updated="retrieveLastComment" />
    <v-btn
      v-if="showAllCommentsText"
      :disabled="loading"
      class="primary--text font-weight-bold mb-1 px-0"
      link
      text
      @click="openCommentsDrawer">
      {{ $t('UIActivity.label.Show_All_Comments', {0: totalCommentsSize}) }}
    </v-btn>
  </div>
</template>

<script>
export default {
  props: {
    activity: {
      type: Object,
      default: null,
    },
    commentTypes: {
      type: Object,
      default: null,
    },
    commentActions: {
      type: Object,
      default: null,
    },
    displayComments: {
      type: Boolean,
      default: false,
    }
  },
  data: () => ({
    comments: [],
    commentsSize: 0,
    totalCommentsSize: 0,
    loading: true,
  }),
  computed: {
    parentCommentClass() {
      return this.commentsSize && 'pb-0 pt-5' || 'pa-0';
    },
    showAllCommentsText() {
      return (this.commentsSize === 1 && !this.displayComments) || (this.commentsSize === 2 && !this.displayComments) || this.commentsSize > this.comments.length;
    }
  },
  watch: {
    displayComments() {
      if (this.displayComments) {
        this.retrieveLastComment();
      }
    }
  },
  created() {
    if (this.activity && this.activity.comments && typeof this.activity.comments === 'object') {
      this.comments = [];
      this.commentsSize = 0;
      this.loading = true;
      this.$nextTick().then(() => {
        this.comments = this.$activityService.computeParentCommentsList(this.activity.comments) || [];
        this.commentsSize = this.activity.commentsCount && Number(this.activity.commentsCount) || 0;
        this.totalCommentsSize = this.activity.totalCommentsCount && Number(this.activity.totalCommentsCount) || 0;
        this.$root.$emit('set-activity-comment-size', this.activity.id, this.commentsSize, this.totalCommentsSize);
        this.$root.$emit('activity-comments-retrieved', this.activity, this.comments);
        this.loading = false;
      });
    } else {
      this.retrieveLastComment();
    }
  },
  methods: {
    retrieveLastComment() {
      this.loading = true;
      // The preview of the activity, which has only the last replies of each comment
      this.$activityService.getActivityById(this.activity.id, this.$activityConstants.COMMENTS_PREVIEW_EXPAND)
        .then(data => {
          this.comments = [];
          this.commentsSize = 0;
          this.$nextTick().then(() => {
            this.comments = this.$activityService.computeParentCommentsList(data?.comments) || [];
            this.commentsSize = data?.commentsCount && Number(data.commentsCount) || 0;
            this.totalCommentsSize = data?.totalCommentsCount && Number(data.totalCommentsCount) || 0;
            this.$root.$emit('set-activity-comment-size', this.activity.id, this.commentsSize, this.totalCommentsSize);
            this.$root.$emit('activity-comments-retrieved', this.activity, this.comments);
          });
        })
        .finally(() => this.loading = false);
    },
    openCommentsDrawer() {
      this.$root.$emit('activity-comments-display', {
        activity: this.activity,
      });
    },
  },
};
</script>
