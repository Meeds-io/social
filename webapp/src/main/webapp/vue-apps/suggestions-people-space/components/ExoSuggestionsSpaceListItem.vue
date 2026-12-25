<template>
  <v-list-item class="suggestions-list-item pa-0">
    <v-list-item-avatar
      :size="avatarSize"
      class="spaceAvatar">
      <v-img
        :lazy-src="avatarUrl || ''"
        :src="avatarUrl || ''"
        transition="none"
        eager />
    </v-list-item-avatar>
    <v-list-item-content class="pb-3">
      <v-list-item-title
        class="suggestions-list-item-title">
        <a :href="url" class="text-color">
          {{ space.displayName }}
        </a>
      </v-list-item-title>
      <v-list-item-subtitle class="suggestions-list-item-subtitle">
        {{ space.members }} {{ $t('spacemember.Label') }}
      </v-list-item-subtitle>
    </v-list-item-content>
    <v-list-item-action class="suggestions-list-item-actions">
      <v-btn-toggle class="transparent">
        <button
          :aria-label="$t('suggestions.space.join', {0: space.displayName})"
          type="button"
          class="btn-reset suggestions-btn-action connexion-accept-btn"
          @click="joinSpace(space)">
          <i class="uiIconPlusLight" aria-hidden="true"></i>
        </button>
        <button
          :aria-label="$t('suggestions.space.ignore', {0: space.displayName})"
          type="button"
          class="btn-reset suggestions-btn-action connexion-refuse-btn"
          @click="ignoredSuggestionSpace(space)">
          <i class="uiIconCloseCircled" aria-hidden="true"></i>
        </button>
      </v-btn-toggle>
    </v-list-item-action>
  </v-list-item>
</template>

<script>
export default {
  props: {
    space: {
      type: Object,
      default: () => null,
    },
    avatarSize: {
      type: Number,
      default: () => 37,
    },
    spacesSuggestionsList: {
      type: Array,
      default: () => []
    }
  },
  computed: {
    avatarUrl() {
      return this.space && this.space.spaceAvatarUrl || `${eXo.env.portal.context}/${eXo.env.portal.rest}/v1/social/spaces/${this.space.spaceUrl}/avatar`;
    },
    url() {
      if (!this.space?.spaceId) {
        return '#';
      }
      return `${eXo.env.portal.context}/s/${this.space.spaceId}`;
    },
  },
  methods: {
    joinSpace(item) {
      this.$spaceService.requestJoin(item.spaceId).then(
        () => {
          this.spacesSuggestionsList.splice(this.spacesSuggestionsList.indexOf(item),1);
        }
      ).catch(e => {
        if (e?.message !== 'space.parentMembershipRequired') {
          throw e;
        }
        this.$root.$emit('alert-message', this.$t('UISpaceAccess.subspace.memberRestrict'), 'error');
      });
    },
    ignoredSuggestionSpace(item) {
      this.$spaceService.ignoreSuggestion(item).then(
        () => {
          this.spacesSuggestionsList.splice(this.spacesSuggestionsList.indexOf(item),1);
        }
      );
    },
  },
};
</script>