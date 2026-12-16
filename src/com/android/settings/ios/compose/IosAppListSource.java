/*
 * SPDX-FileCopyrightText: 2026 Gustyx-Power
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.ios.compose;

import androidx.lifecycle.AndroidViewModel;

import com.android.settingslib.spa.framework.util.StateFlowBridge;
import com.android.settingslib.spa.widget.ui.SpinnerOption;
import com.android.settingslib.spaprivileged.model.app.AppEntry;
import com.android.settingslib.spaprivileged.model.app.AppListData;
import com.android.settingslib.spaprivileged.model.app.AppListModel;
import com.android.settingslib.spaprivileged.model.app.AppListViewModel;
import com.android.settingslib.spaprivileged.model.app.AppRecord;
import com.android.settingslib.spaprivileged.template.app.AppListConfig;

import kotlinx.coroutines.flow.Flow;
import kotlinx.coroutines.flow.MutableStateFlow;

import java.util.List;

/**
 * Lets {@link IosAppListKt} draw the list that SettingsLib loads, filters and sorts.
 *
 * <p>The view model of SettingsLib is internal to its Kotlin module. Java does not know that
 * visibility, so this is the one place that names those types, and it only hands out public ones.
 */
final class IosAppListSource<T extends AppRecord> {
    private final AppListViewModel<T> mModel;

    @SuppressWarnings("unchecked")
    IosAppListSource(AndroidViewModel model) {
        mModel = (AppListViewModel<T>) model;
    }

    @SuppressWarnings("unchecked")
    static Class<AndroidViewModel> modelClass() {
        return (Class<AndroidViewModel>) (Class<?>) AppListViewModel.class;
    }

    StateFlowBridge<AppListConfig> getConfig() {
        return mModel.getAppListConfig();
    }

    StateFlowBridge<AppListModel<T>> getListModel() {
        return mModel.getListModel();
    }

    StateFlowBridge<Boolean> getShowSystem() {
        return mModel.getShowSystem();
    }

    StateFlowBridge<String> getSearchQuery() {
        return mModel.getSearchQuery();
    }

    MutableStateFlow<Integer> getOption() {
        return mModel.getOptionFlow();
    }

    Flow<List<SpinnerOption>> getSpinnerOptions() {
        return mModel.getSpinnerOptionsFlow();
    }

    /** Emits values for {@link #entriesOf} and {@link #optionOf}. */
    @SuppressWarnings("unchecked")
    Flow<Object> getData() {
        return (Flow<Object>) (Flow<?>) mModel.getAppListDataFlow();
    }

    @SuppressWarnings("unchecked")
    List<AppEntry<T>> entriesOf(Object data) {
        return ((AppListData<T>) data).getAppEntries();
    }

    int optionOf(Object data) {
        return ((AppListData<?>) data).getOption();
    }

    void reloadApps() {
        mModel.reloadApps();
    }
}
