<template>
  <div
    :class="collapsed && !fullContent && readMore && 'mb-3'"
    class="position-relative">
    <dynamic-html-element
      v-if="isBodyNotEmpty"
      :html="bodyElement"
      :element="element"
      :class="bodyClass"
      class="reset-style-box rich-editor-content text-break mb-0"
      dir="auto" />
    <v-btn
      v-if="collapsed && (fullContent || readMore)"
      :aria-expanded="String(fullContent)"
      :class="!fullContent && (!isComment && 'linear-gradient-app-background' || 'linear-gradient-comment-background')"
      class="d-flex ms-auto mb-0 pb-2px pl-2 pr-0 height-auto text-light-color r-0 b-0 hover-underline hover-blue-color"
      text
      plain
      @click="displayFullContent">
      <span class="pl-6">{{ fullContent && $t('UIActivity.label.seeLess') || $t('UIActivity.label.seeMore') }}</span>
    </v-btn>
  </div>
</template>

<script>
import {followText, unfollowText} from '../../../js/TextMeasure.js';

export default {
  props: {
    activity: {
      type: Object,
      default: null,
    },
    activityTypeExtension: {
      type: Object,
      default: null,
    },
    isActivityDetail: {
      type: Boolean,
      default: false,
    },
    loading: {
      type: Boolean,
      default: false,
    },
    collapsed: {
      type: Boolean,
      default: true
    }
  },
  data: () => ({
    body: null,
    fullContent: false,
    displayReadMoreButton: false,
    followedElement: null
  }),
  computed: {
    bodyElement() {
      if (!this.body) {
        return '';
      }
      const parser = new DOMParser();
      const doc = parser.parseFromString(this.body, 'text/html');
      doc.querySelectorAll('oembed').forEach(el => el.remove());
      return doc.body.innerHTML;
    },
    getBody() {
      return this.activityTypeExtension && this.activityTypeExtension.getBody;
    },
    activityId() {
      return this.activity && this.activity.id;
    },
    isBodyNotEmpty() {
      return this.body && this.$utils.trim(this.body).length;
    },
    useParagraph() {
      return !this.body.includes('</p>');
    },
    element() {
      return this.useParagraph && 'p' || 'div';
    },
    isComment() {
      return this.activity && this.activity.activityId;
    },
    bodyClass() {
      return `${this.isComment && 'rich-editor-content' || 'postContent text-color py-0'} ${this.collapsed && !this.fullContent && 'text-truncate-4' || ''}`;
    },
    readMore() {
      return this.displayReadMoreButton;
    }
  },
  watch: {
    loading() {
      if (this.loading) {
        this.$nextTick().then(() => this.retrieveActivityProperties());
      }
    },
  },
  created() {
    this.retrieveActivityProperties();
  },
  mounted() {
    this.$tagService.initTags(this.$t('Tag.tooltip.startSearch'));
    this.followContent();
  },
  updated() {
    // a render may give the text another element, or its first one
    this.followContent();
  },
  beforeDestroy() {
    unfollowText(this.followedElement);
  },
  methods: {
    retrieveActivityProperties() {
      this.body = this.getBody && this.getBody(this.activity, this.isActivityDetail);
    },
    displayReadMore() {
      if (this.fullContent) {
        // the expanded content never overflows: keep the button, now 'see less', to collapse it again
        return;
      }
      const elem = this.getEditorContentElement();
      this.displayReadMoreButton = elem && elem?.scrollHeight > elem?.clientHeight;
    },
    displayFullContent() {
      this.fullContent = !this.fullContent;
    },
    getEditorContentElement() {
      return this.$el.querySelector('.rich-editor-content');
    },
    followContent() {
      this.followedElement = followText(this.getEditorContentElement(), this.displayReadMore, this.followedElement);
    },
  },
};
</script>
