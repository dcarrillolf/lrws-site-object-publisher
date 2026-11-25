package com.custom.site.fragment.propagation.portlet.action;

import com.custom.site.fragment.propagation.constants.SiteFragmentPropagationMVCCommandNames;
import com.custom.site.fragment.propagation.constants.SiteFragmentPropagationPortletKeys;
import com.custom.site.fragment.propagation.service.FragmentPropagationService;

import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCResourceCommand;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.ParamUtil;
import com.liferay.portal.kernel.util.StringUtil;

import jakarta.portlet.ResourceRequest;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Custom
 */
@Component(
	property = {
		"jakarta.portlet.name=" + SiteFragmentPropagationPortletKeys.SITE_FRAGMENT_PROPAGATION,
		"mvc.command.name=" + SiteFragmentPropagationMVCCommandNames.LAUNCH_EXECUTION
	},
	service = MVCResourceCommand.class
)
public class LaunchExecutionMVCResourceCommand
	extends BaseFragmentPropagationMVCResourceCommand {

	@Override
	protected Object getResult(
			ResourceRequest resourceRequest, ThemeDisplay themeDisplay,
			long groupId)
		throws PortalException {

		long backgroundTaskId = _fragmentPropagationService.launch(
			themeDisplay.getUser(), groupId,
			StringUtil.split(
				ParamUtil.getString(resourceRequest, "fragmentEntryIds"), 0L),
			ParamUtil.getBoolean(resourceRequest, "onlyOutdated"));

		return JSONUtil.put("backgroundTaskId", backgroundTaskId);
	}

	@Override
	protected boolean isWrite() {
		return true;
	}

	@Reference
	private FragmentPropagationService _fragmentPropagationService;

}
