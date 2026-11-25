package com.custom.site.fragment.propagation.portlet.action;

import com.custom.site.fragment.propagation.constants.SiteFragmentPropagationMVCCommandNames;
import com.custom.site.fragment.propagation.constants.SiteFragmentPropagationPortletKeys;
import com.custom.site.fragment.propagation.service.FragmentPropagationService;

import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCResourceCommand;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.ParamUtil;

import jakarta.portlet.ResourceRequest;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Custom
 */
@Component(
	property = {
		"jakarta.portlet.name=" + SiteFragmentPropagationPortletKeys.SITE_FRAGMENT_PROPAGATION,
		"mvc.command.name=" + SiteFragmentPropagationMVCCommandNames.GET_USAGES
	},
	service = MVCResourceCommand.class
)
public class GetUsagesMVCResourceCommand
	extends BaseFragmentPropagationMVCResourceCommand {

	@Override
	protected Object getResult(
			ResourceRequest resourceRequest, ThemeDisplay themeDisplay,
			long groupId)
		throws PortalException {

		int start = Math.max(ParamUtil.getInteger(resourceRequest, "start"), 0);

		int end = Math.min(
			Math.max(ParamUtil.getInteger(resourceRequest, "end", 200), start),
			start + 500);

		return _fragmentPropagationService.getUsages(
			groupId, ParamUtil.getLong(resourceRequest, "fragmentEntryId"),
			start, end, themeDisplay.getLocale());
	}

	@Reference
	private FragmentPropagationService _fragmentPropagationService;

}
