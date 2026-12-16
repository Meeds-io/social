<template>
  <exo-drawer
    ref="userLanguageDrawer"
    class="userLanguageDrawer"
    allow-expand
    right>
    <template slot="title">
      {{ $t('UserSettings.language') }}
    </template>
    <template v-if="languages && languages.length" slot="content">
      <v-radio-group v-model="value" class="px-4">
        <v-radio
          v-for="lang in languages"
          :key="lang.value"
          :label="lang.text"
          :value="lang.value"
          class="text-capitalize" />
      </v-radio-group>
    </template>
    <template slot="footer">
      <div class="d-flex">
        <v-spacer />
        <v-btn
          class="btn me-2"
          @click="cancel">
          {{ $t('UserSettings.button.cancel') }}
        </v-btn>
        <v-btn
          :loading="saving"
          class="btn btn-primary"
          @click="saveLanguage">
          {{ $t('UserSettings.button.apply') }}
        </v-btn>
      </div>
    </template>
  </exo-drawer>
</template>

<script>
export default {
  props: {
    value: {
      type: String,
      default: null,
    },
    languages: {
      type: Array,
      default: null,
    },
  },
  data: () => ({
    saving: false,
  }),
  methods: {
    open() {
      this.$refs.userLanguageDrawer.open();
    },
    saveLanguage() {
      this.saving = true;
      return this.$userService.saveLanguage(this.value)
        .then(() => window.location.replace(this.getUrlWithoutLanguage()))
        .catch(e => {
          this.saving = false;
          // A language the platform no longer offers is told apart from any other failure
          const key = e?.message === 'LANGUAGE:INVALID' ? 'UserSettings.language.invalid' : 'UserSettings.language.error';
          document.dispatchEvent(new CustomEvent('alert-message', {detail: {
            alertType: 'error',
            alertMessage: this.$t(key),
          }}));
        });
    },
    // The page is reloaded at its address without a language, so that it shows in the language saved
    getUrlWithoutLanguage() {
      const context = eXo.env.portal.context;
      const path = window.location.pathname.substring(context.length);
      const segments = path.split('/');
      const names = [eXo.env.portal.language, ...(this.languages || []).map(language => language.value)]
        .filter(Boolean)
        .map(language => language.replace('_', '-').toLowerCase());
      if (segments[1] && names.includes(segments[1].replace('_', '-').toLowerCase())) {
        segments.splice(1, 1);
      }
      return `${context}${segments.join('/')}${window.location.search}${window.location.hash}`;
    },
    cancel() {
      this.$refs.userLanguageDrawer.close();
    },
  },
};
</script>

