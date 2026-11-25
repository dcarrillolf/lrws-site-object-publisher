package com.custom.site.fragment.propagation.application.list;

import com.custom.site.fragment.propagation.constants.SiteFragmentPropagationPortletKeys;
import com.custom.site.fragment.propagation.security.permission.FragmentPropagationPermission;

import com.liferay.application.list.BasePanelApp;
import com.liferay.application.list.PanelApp;
import com.liferay.application.list.constants.PanelCategoryKeys;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.model.Portlet;
import com.liferay.portal.kernel.security.permission.PermissionChecker;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * Site Administration > Publishing > Fragment Propagation. Not available
 * as a widget: the portlet is hidden from the Add menu. The entry is only
 * shown to users allowed by FragmentPropagationPermission.
 *
 * @author Custom
 */
@Component(
	property = {
		"panel.app.order:Integer=1000",
		"panel.category.key=" + PanelCategoryKeys.SITE_ADMINISTRATION_PUBLISHING
	},
	service = PanelApp.class
)
public class SiteFragmentPropagationPanelApp extends BasePanelApp {

	@Override
	public Portlet getPortlet() {
		return _portlet;
	}

	@Override
	public String getPortletId() {
		return SiteFragmentPropagationPortletKeys.SITE_FRAGMENT_PROPAGATION;
	}

	@Override
	public boolean isShow(PermissionChecker permissionChecker, Group group)
		throws PortalException {

		if (!FragmentPropagationPermission.contains(permissionChecker, group)) {

			return false;
		}

		return super.isShow(permissionChecker, group);
	}

	@Reference(
		target = "(jakarta.portlet.name=" + SiteFragmentPropagationPortletKeys.SITE_FRAGMENT_PROPAGATION + ")"
	)
	private Portlet _portlet;

}
