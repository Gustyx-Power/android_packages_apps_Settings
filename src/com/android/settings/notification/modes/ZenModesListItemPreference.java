/*
 * Copyright (C) 2024 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.settings.notification.modes;

import static com.android.settings.Utils.createAccessibleSequence;

import android.app.AutomaticZenRule;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settings.ios.IosDetailRow;
import com.android.settings.ios.IosPages;
import com.android.settings.ios.IosTileRow;
import com.android.settings.notification.FutureUtil;
import com.android.settingslib.RestrictedPreference;
import com.android.settingslib.Utils;
import com.android.settingslib.notification.modes.ZenIconLoader;
import com.android.settingslib.notification.modes.ZenMode;
import com.android.settingslib.notification.modes.ZenModeDescriptions;

import com.google.common.base.Strings;

import java.util.concurrent.Executor;

/**
 * Preference representing a single mode item on the modes aggregator page. Clicking on this
 * preference leads to an individual mode's configuration page.
 */
class ZenModesListItemPreference extends RestrictedPreference
        implements IosDetailRow, IosTileRow {

    private final Context mContext;
    private final ZenIconLoader mIconLoader;
    private final Executor mUiExecutor;
    private final ZenModeDescriptions mDescriptions;
    private ZenMode mZenMode;

    private TextView mTitleView;
    private TextView mSummaryView;

    ZenModesListItemPreference(Context context, ZenIconLoader iconLoader, ZenMode zenMode) {
        this(context, iconLoader, context.getMainExecutor(), zenMode);
    }

    @VisibleForTesting
    ZenModesListItemPreference(Context context, ZenIconLoader iconLoader, Executor uiExecutor,
            ZenMode zenMode) {
        super(context);
        mContext = context;
        mIconLoader = iconLoader;
        mUiExecutor = uiExecutor;
        mDescriptions = new ZenModeDescriptions(context);
        setZenMode(zenMode);
        setKey(zenMode.getId());
    }


    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        if (holder.findViewById(android.R.id.title) instanceof TextView titleView) {
            mTitleView = titleView;
        }
        if (holder.findViewById(android.R.id.summary) instanceof TextView summaryView) {
            mSummaryView = summaryView;
        }
        updateTextColor(mZenMode);
    }

    /** The colors that iOS gives to its Focus modes. */
    @Override
    public int getTileColor() {
        if (mZenMode.isManualDnd()) {
            return R.color.ios_icon_indigo;
        }
        return switch (mZenMode.getType()) {
            case AutomaticZenRule.TYPE_BEDTIME -> R.color.ios_icon_sky;
            case AutomaticZenRule.TYPE_DRIVING -> R.color.ios_icon_blue;
            case AutomaticZenRule.TYPE_SCHEDULE_TIME,
                    AutomaticZenRule.TYPE_SCHEDULE_CALENDAR -> R.color.ios_icon_orange;
            case AutomaticZenRule.TYPE_THEATER -> R.color.ios_icon_pink;
            case AutomaticZenRule.TYPE_MANAGED -> R.color.ios_icon_gray;
            default -> R.color.ios_icon_purple;
        };
    }

    @Override
    public void onClick() {
        ZenSubSettingLauncher.forModeFragment(mContext, ZenModeFragment.class, mZenMode.getId(),
                SettingsEnums.ZEN_PRIORITY_MODES_LIST).launch();
    }

    public void setZenMode(ZenMode zenMode) {
        ZenMode previous = mZenMode;
        mZenMode = zenMode;
        if (zenMode.equals(previous)) {
            return;
        }

        setTitle(mZenMode.getName());
        ZenMode.Status status = zenMode.getStatus();
        String statusText = getStatusText(status, mDescriptions.getTriggerDescription(zenMode));
        String triggerDescriptionForA11y = mDescriptions.getTriggerDescriptionForAccessibility(
                zenMode);

        if (triggerDescriptionForA11y != null) {
            setSummary(createAccessibleSequence(statusText,
                    getStatusText(status, triggerDescriptionForA11y)));
        } else {
            setSummary(statusText);
        }

        // The tile is larger than the bare icon.
        setIconSize(IosPages.isEnabled(mContext) ? ICON_SIZE_DEFAULT : ICON_SIZE_SMALL);
        FutureUtil.whenDone(
                mIconLoader.getIcon(mContext, mZenMode),
                icon -> setIcon(
                        zenMode.isActive()
                                ? IconUtil.applyAccentTint(mContext, icon.drawable())
                                : IconUtil.applyNormalTint(mContext, icon.drawable())),
                mUiExecutor);

        updateTextColor(zenMode);
    }

    private String getStatusText(ZenMode.Status status, String triggerDescription) {
        return switch (status) {
            case ENABLED_AND_ACTIVE ->
                    Strings.isNullOrEmpty(triggerDescription)
                            ? mContext.getString(R.string.zen_mode_active_text)
                            : mContext.getString(
                                    R.string.zen_mode_format_status_and_trigger,
                                    mContext.getString(R.string.zen_mode_active_text),
                                    triggerDescription);
            case ENABLED -> Strings.isNullOrEmpty(triggerDescription) && IosPages.isEnabled(mContext)
                    ? mContext.getString(R.string.switch_off_text)
                    : Strings.nullToEmpty(triggerDescription);
            case DISABLED_BY_USER -> mContext.getString(R.string.zen_mode_disabled_by_user);
            case DISABLED_BY_OTHER -> mContext.getString(R.string.zen_mode_disabled_needs_setup);
        };
    }

    private void updateTextColor(@Nullable ZenMode zenMode) {
        boolean isActive = zenMode != null && zenMode.isActive();
        if (mTitleView != null) {
            mTitleView.setTextColor(Utils.getColorAttr(mContext,
                    isActive ? android.R.attr.colorAccent : android.R.attr.textColorPrimary));
        }
        if (mSummaryView != null) {
            mSummaryView.setTextColor(Utils.getColorAttr(mContext,
                    isActive ? android.R.attr.colorAccent : android.R.attr.textColorSecondary));
        }
    }

    @VisibleForTesting(otherwise = VisibleForTesting.NONE)
    ZenMode getZenMode() {
        return mZenMode;
    }
}
