<%@ page import="org.exoplatform.social.webui.Utils" %>
<%@ page import="io.meeds.social.portlet.SearchFieldPortlet" %>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<portlet:defineObjects />
<portlet:actionURL var="saveSettingsUrl" />
<portlet:resourceURL var="settingsUrl" />
<%
  String appId = "searchField" + renderRequest.getWindowID();
  if (Boolean.TRUE.equals(request.getAttribute("shown"))) {
    boolean canEdit = Boolean.TRUE.equals(request.getAttribute("canEdit"));
    String settings = SearchFieldPortlet.getSettingsJson(renderRequest.getPreferences(),
                                                         (String) request.getAttribute("settingName"),
                                                         request.getRemoteUser(),
                                                         canEdit);
    Object connectors = request.getAttribute("connectors");
    boolean allowHiding = Boolean.TRUE.equals(request.getAttribute("allowHiding"));
    boolean hidden = Boolean.TRUE.equals(request.getAttribute("hidden"));
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application v-application--is-ltr theme--light"
    id="<%=appId%>">
    <script type="text/javascript">
      require(['PORTLET/social/SearchField'], app => app.init(<%=Utils.toScriptString(appId)%>, {
        ...JSON.parse(<%=settings == null ? "null" : Utils.toScriptString(settings)%>),
        connectors: JSON.parse(<%=connectors == null ? "null" : Utils.toScriptString(connectors)%>),
        canEdit: <%=canEdit%>,
        allowHiding: <%=allowHiding%>,
        hidden: <%=hidden%>,
        saveSettingsUrl: <%=Utils.toScriptString(saveSettingsUrl)%>,
        settingsUrl: <%=Utils.toScriptString(settingsUrl)%>,
      }));
    </script>
  </div>
</div>
<% } %>
