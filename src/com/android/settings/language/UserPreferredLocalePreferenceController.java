/**
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.language;

import static com.android.settings.localepicker.LocaleDialogFragment.DIALOG_CONFIRM_SYSTEM_DEFAULT;
import static com.android.settings.localepicker.LocaleDialogFragment.DIALOG_NOT_AVAILABLE_LOCALE_WITH_CANCEL;
import static com.android.settings.localepicker.LocaleDialogFragment.DIALOG_REMOVE_AND_CHANGE_SYSTEM_LOCALE;
import static com.android.settings.localepicker.LocaleDialogFragment.DIALOG_REMOVE_LOCALE;
import static com.android.settings.localepicker.LocaleUtils.getFirstTranslatedLocalePosition;
import static com.android.settings.localepicker.LocaleUtils.getUserLocaleList;

import android.app.LocaleManager;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.os.LocaleList;
import android.os.UserManager;
import android.util.ArrayMap;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.ViewModelStoreOwner;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.internal.app.LocalePicker;
import com.android.internal.app.LocaleStore;
import com.android.settings.core.BasePreferenceController;
import com.android.settings.ios.IosPages;
import com.android.settings.localepicker.NotificationController;
import com.android.settings.overlay.FeatureFactory;
import com.android.settings.R;
import com.android.settingslib.core.instrumentation.MetricsFeatureProvider;
import com.android.settingslib.core.lifecycle.Lifecycle;
import com.android.settingslib.widget.OrderMenuPreference;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class UserPreferredLocalePreferenceController extends BasePreferenceController implements
        LifecycleObserver, DefaultLifecycleObserver {
    private static final String TAG = "UserPreferredLocalePreferenceController";
    private static final String KEY_PREFERENCE_CATEGORY_LANGUAGES =
            "languages_category";
    private static final String KEY_PREFERENCE_USER_PREFERRED_LOCALE_LIST =
            "user_preferred_locale_list";

    private PreferenceCategory mPreferenceCategory;
    private Map<String, OrderMenuPreference> mPreferences;
    private MetricsFeatureProvider mMetricsFeatureProvider;
    private List<LocaleStore.LocaleInfo> mUpdatedLocaleInfoList;
    private LocaleStore.LocaleInfo mSelectedLocaleInfo;
    private int mMenuItemId;
    private LanguageAndRegionViewModel mViewModel;
    private boolean mEditing;

    @SuppressWarnings("NullAway")
    public UserPreferredLocalePreferenceController(@NonNull Context context,
            @NonNull String preferenceKey) {
        super(context, preferenceKey);
        mPreferences = new ArrayMap<>();
        mMetricsFeatureProvider = FeatureFactory.getFeatureFactory().getMetricsFeatureProvider();
    }

    @SuppressWarnings("NullAway")
    public UserPreferredLocalePreferenceController(@NonNull Context context,
            @NonNull String preferenceKey, @NonNull Lifecycle lifecycle,
            @NonNull LifecycleOwner lifecycleOwner) {
        super(context, preferenceKey);
        mPreferences = new ArrayMap<>();
        mMetricsFeatureProvider = FeatureFactory.getFeatureFactory().getMetricsFeatureProvider();
        mViewModel = new ViewModelProvider((ViewModelStoreOwner) lifecycleOwner).get(
                LanguageAndRegionViewModel.class);
        if (lifecycle != null) {
            lifecycle.addObserver(this);
        }
    }

    @Override
    public void displayPreference(@NonNull PreferenceScreen screen) {
        super.displayPreference(screen);
        Log.d(TAG, "displayPreference");
        mPreferenceCategory = screen.findPreference(KEY_PREFERENCE_CATEGORY_LANGUAGES);
        updatePreferences();
    }

    void updatePreferences() {
        if (mPreferenceCategory == null) {
            Log.d(TAG, "updatePreferences, mPreferenceCategory is null");
            return;
        }

        final Map<String, OrderMenuPreference> existingPreferences = mPreferences;
        mPreferences = new ArrayMap<>();
        setupPreference(existingPreferences);

        for (OrderMenuPreference pref : existingPreferences.values()) {
            mPreferenceCategory.removePreference(pref);
        }
    }

    @VisibleForTesting
    void setupPreference(Map<String, OrderMenuPreference> existingPreferences) {
        Log.d(TAG, "setupPreference");
        boolean ios = IosPages.isEnabled(mContext);
        List<LocaleStore.LocaleInfo> localeInfoList = localesForPage();
        int listSize = localeInfoList.size();
        Locale primary = ios && listSize > 0 ? localeInfoList.stream()
                .filter(LocaleStore.LocaleInfo::isTranslated).findFirst()
                .orElse(localeInfoList.get(0)).getLocale() : Locale.getDefault();
        for (int i = 0; i < listSize; i++) {
            LocaleStore.LocaleInfo localeInfo = localeInfoList.get(i);
            OrderMenuPreference pref = existingPreferences.remove(localeInfo.getId());
            if (pref == null) {
                pref = new OrderMenuPreference(mContext);
                if (ios) {
                    pref.setWidgetLayoutResource(R.layout.ios_language_menu);
                }
                mPreferenceCategory.addPreference(pref);
            }
            String localeName = localeInfo.getFullNameNative();
            pref.setTitle(localeName);
            String summary = null;
            if (!localeInfo.isTranslated()) {
                summary = mContext.getString(R.string.locale_not_translated);
            } else if (localeInfo.getLocale().equals(primary)) {
                summary = mContext.getString(R.string.desc_current_default_language);
            } else if (ios) {
                summary = localeInfo.getLocale().getDisplayName(
                        mContext.getResources().getConfiguration().getLocales().get(0));
            }
            pref.setSummary(summary);
            pref.setKey(localeInfo.toString());
            if (listSize == 1 || (ios && !mEditing)) {
                pref.setMenuButtonVisible(false);
            } else {
                pref.setMenuButtonVisible(true);
                int menuId = R.menu.preferred_locale_menu;
                if (i == 0) {
                    menuId = R.menu.preferred_locale_menu_down;
                } else if (i == 1) {
                    menuId = listSize == 2
                            ? R.menu.preferred_locale_menu_up
                            : R.menu.preferred_locale_menu_up_down;
                } else if (i == (listSize - 1)) {
                    menuId = R.menu.preferred_locale_menu_top;
                }
                pref.setOnPostInflateListener((menu, preference) -> {
                        for (int j = 0; j < menu.size(); j++) {
                            int itemId = menu.getItem(j).getItemId();
                            int descriptionId = R.string.description_menu_move_locale_up;
                            if (itemId == R.id.move_down) {
                                descriptionId = R.string.description_menu_move_locale_down;
                            } else if (itemId == R.id.remove) {
                                descriptionId = R.string.description_menu_remove_locale;
                            } else if (itemId == R.id.move_top) {
                                descriptionId = R.string.description_menu_move_locale_top;
                            }
                            menu.getItem(j).setContentDescription(mContext.getString(
                                    descriptionId, localeName));
                        }
                });
                pref.setMenuButtonContentDescription(
                        mContext.getString(R.string.action_label_menu_option,
                                localeInfo.getFullNameNative()));
                pref.setMenuResId(menuId);
                pref.setMenuItemClickListener((item, preference) -> {
                    int menuItemId = item.getItemId();
                    if (ios && (!mEditing || !canApply(localeInfo, menuItemId)
                            || !localeInfoList.equals(localesForPage()))) {
                        updatePreferences();
                        return true;
                    }
                    mMenuItemId = menuItemId;
                    if (menuItemId == R.id.move_top || menuItemId == R.id.move_up
                            || menuItemId == R.id.move_down) {
                        LocaleStore.LocaleInfo saved = localeInfo;
                        mSelectedLocaleInfo = saved;
                        int position = localeInfoList.indexOf(localeInfo);
                        localeInfoList.remove(position);
                        int actionId = SettingsEnums.ACTION_MOVE_LANGUAGE_TOP;
                        int toPosition = 0; // menuItemId is R.id.move_top
                        if (menuItemId == R.id.move_up) {
                            toPosition = position - 1;
                            actionId = SettingsEnums.ACTION_MOVE_LANGUAGE_UP;
                        } else if (menuItemId == R.id.move_down) {
                            toPosition = position + 1;
                            actionId = SettingsEnums.ACTION_MOVE_LANGUAGE_DOWN;
                        }
                        localeInfoList.add(toPosition, saved);
                        mUpdatedLocaleInfoList = localeInfoList;
                        showConfirmDialog(localeInfoList);
                        mMetricsFeatureProvider.action(mContext, actionId);
                    } else {
                        NotificationController controller = NotificationController.getInstance(
                                mContext);
                        controller.removeNotificationInfo(
                                localeInfo.getLocale().toLanguageTag());
                        mSelectedLocaleInfo = localeInfo;
                        int position = localeInfoList.indexOf(localeInfo);
                        localeInfoList.remove(position);
                        mUpdatedLocaleInfoList = localeInfoList;
                        if (localeInfo.isTranslated() && (position == 0
                                || primary.equals(localeInfo.getLocale()))) {
                            LocaleStore.LocaleInfo defaultAfterChange =
                                    localeInfoList.stream().filter(
                                            first -> first.isTranslated()).findFirst().orElse(
                                            localeInfoList.get(0));
                            mViewModel.setDefaultAfterChange(defaultAfterChange);
                            mViewModel.setSelectedLocaleInfo(mSelectedLocaleInfo);
                            mViewModel.setDialogType(DIALOG_REMOVE_AND_CHANGE_SYSTEM_LOCALE);
                        } else {
                            mViewModel.setDefaultAfterChange(localeInfo);
                            mViewModel.setDialogType(DIALOG_REMOVE_LOCALE);
                        }
                    }
                    updatePreferences();
                    return true;
                });
            }
            if (ios) {
                pref.setOrder(i);
            }
            pref.setNumber(ios ? 0 : i + 1);
            pref.setShowIconsInPopupMenu(true);
            mPreferences.put(localeInfo.getId(), pref);
        }
    }

    void setEditing(boolean editing) {
        mEditing = editing;
        updatePreferences();
    }

    private List<LocaleStore.LocaleInfo> localesForPage() {
        if (!IosPages.isEnabled(mContext)) {
            return getUserLocaleList();
        }
        // A language override for Settings must not become a preferred system language.
        LocaleList locales = mContext.getSystemService(LocaleManager.class).getSystemLocales();
        List<LocaleStore.LocaleInfo> result = new ArrayList<>();
        for (int i = 0; i < locales.size(); i++) {
            result.add(LocaleStore.getLocaleInfo(locales.get(i)));
        }
        return result;
    }

    boolean canApply(LocaleStore.LocaleInfo item, int action) {
        if (mContext.getSystemService(UserManager.class).hasUserRestriction(
                UserManager.DISALLOW_CONFIG_LOCALE)) {
            return false;
        }
        List<LocaleStore.LocaleInfo> list = localesForPage();
        int index = list.stream().map(LocaleStore.LocaleInfo::getId).toList().indexOf(item.getId());
        return list.size() > 1 && index >= 0
                && (action != R.id.move_up || index > 0)
                && (action != R.id.move_down || index + 1 < list.size());
    }

    void drag(String key, String destination) {
        List<LocaleStore.LocaleInfo> list = localesForPage();
        List<String> keys = list.stream().map(LocaleStore.LocaleInfo::toString).toList();
        int from = keys.indexOf(key);
        int to = keys.indexOf(destination);
        if (!mEditing || from < 0 || to < 0 || from == to
                || !canApply(list.get(from), R.id.ios_language_handle)) {
            return;
        }
        mViewModel.mDragSource = String.join(",", keys);
        mViewModel.mDragFrom = from;
        mViewModel.mDragTo = to;
        mSelectedLocaleInfo = list.get(from);
        mMenuItemId = R.id.ios_language_handle;
        mUpdatedLocaleInfoList = reordered(list);
        showConfirmDialog(mUpdatedLocaleInfoList);
    }

    private List<LocaleStore.LocaleInfo> reordered(List<LocaleStore.LocaleInfo> list) {
        List<String> tags = list.stream().map(LocaleStore.LocaleInfo::getId).toList();
        return IosLanguageOrder.move(tags, mViewModel.mDragFrom, mViewModel.mDragTo).stream()
                .map(tag -> list.get(tags.indexOf(tag))).toList();
    }

    void confirmDrag() {
        List<LocaleStore.LocaleInfo> list = localesForPage();
        String source = String.join(",", list.stream().map(LocaleStore.LocaleInfo::toString).toList());
        if (source.equals(mViewModel.mDragSource) && list.size() > 1
                && canApply(list.get(0), R.id.ios_language_handle)) {
            mUpdatedLocaleInfoList = reordered(list);
            doTheUpdate();
        } else {
            updatePreferences();
        }
        mViewModel.mDragSource = "";
    }

    protected void showConfirmDialog(List<LocaleStore.LocaleInfo> localeInfoList) {
        // localeInfoList is the list after user reorders
        LocaleStore.LocaleInfo firstLocaleInfo = localeInfoList.get(0);
        // LocalePicker.getLocales() is the list before user reorders
        boolean ios = IosPages.isEnabled(mContext);
        Locale defaultBeforeChange = ios ? localesForPage().get(0).getLocale()
                : LocalePicker.getLocales().get(0);
        LocaleStore.LocaleInfo defaultAfterChange = localeInfoList.stream()
                .filter(i -> i.isTranslated()).findFirst().orElse(firstLocaleInfo);
        boolean isSelectedLocaleInfoTranslated = mSelectedLocaleInfo.isTranslated();
        boolean isSameDefaultInList = (ios ? defaultBeforeChange : Locale.getDefault())
                .equals(defaultAfterChange.getLocale());
        if (localeInfoList.size() == 2) {
            boolean allTranslated = localeInfoList.stream()
                    .allMatch(LocaleStore.LocaleInfo::isTranslated);
            if (allTranslated) {
                // All languages in the list are translated.
                setViewModelData(defaultAfterChange, mSelectedLocaleInfo, mMenuItemId,
                        DIALOG_CONFIRM_SYSTEM_DEFAULT);
            } else {
                // One is translated, the other is non-translated.
                if (mMenuItemId == R.id.move_up || (mMenuItemId == R.id.ios_language_handle
                        && mViewModel.mDragTo == 0)) {
                    if (!isSelectedLocaleInfoTranslated) {
                        setViewModelData(mSelectedLocaleInfo, mSelectedLocaleInfo, mMenuItemId,
                                DIALOG_NOT_AVAILABLE_LOCALE_WITH_CANCEL);
                    } else {
                        doTheUpdate();
                    }
                } else {
                    if (isSameDefaultInList) {
                        doTheUpdate();
                    } else {
                        setViewModelData(defaultAfterChange, mSelectedLocaleInfo, mMenuItemId,
                                DIALOG_NOT_AVAILABLE_LOCALE_WITH_CANCEL);
                    }
                }
            }
        } else {
            boolean allNotTranslated = localeInfoList.stream()
                    .noneMatch(LocaleStore.LocaleInfo::isTranslated);
            boolean isSystemDefaultChanged =
                    defaultBeforeChange != null && !defaultBeforeChange.equals(
                            defaultAfterChange.getLocale());
            if (allNotTranslated) {
                if (isSystemDefaultChanged) {
                    setViewModelData(defaultAfterChange, mSelectedLocaleInfo, mMenuItemId,
                            DIALOG_NOT_AVAILABLE_LOCALE_WITH_CANCEL);
                } else {
                    doTheUpdate();
                }
            } else {
                if (isSameDefaultInList && (
                        isSelectedLocaleInfoTranslated ||
                                (defaultBeforeChange.equals(mSelectedLocaleInfo.getLocale())
                                        && firstLocaleInfo.getLocale().equals(
                                        defaultAfterChange.getLocale()))
                                || firstLocaleInfo.getLocale().equals(defaultBeforeChange))) {
                    // Case 1: unavailable + supported 1 + supported 2,	Move supported 1 to top
                    // Case 2: supported + unavailable 1 + unavailable 2, Move supported to last
                    // Case 3: unavailable 1 + supported + unavailable 2, Move supported to top
                    // Case 4: unavailable 1 + supported + unavailable 2, Move unavailable 1 to last
                    // Case 5: unavailable 1 + unavailable 2 + supported, Move supported to top
                    doTheUpdate();
                } else if (isSelectedLocaleInfoTranslated && isSystemDefaultChanged) {
                    // System language is changed
                    setViewModelData(defaultAfterChange, mSelectedLocaleInfo, mMenuItemId,
                            DIALOG_CONFIRM_SYSTEM_DEFAULT);
                } else {
                    setViewModelData(
                            !isSystemDefaultChanged ? mSelectedLocaleInfo : firstLocaleInfo,
                            mSelectedLocaleInfo, mMenuItemId,
                            DIALOG_NOT_AVAILABLE_LOCALE_WITH_CANCEL);
                }
            }
        }
    }

    private void setViewModelData(LocaleStore.LocaleInfo defaultAfterChange,
            LocaleStore.LocaleInfo selectedLocaleInfo, int menuItemId, Integer type) {
        mViewModel.setDefaultAfterChange(defaultAfterChange);
        mViewModel.setSelectedLocaleInfo(selectedLocaleInfo);
        mViewModel.setMenuItemId(menuItemId);
        mViewModel.setDialogType(type);
    }

    public void doTheUpdate() {
        LocaleList localeList = new LocaleList(mUpdatedLocaleInfoList.stream()
                .map(LocaleStore.LocaleInfo::getLocale)
                .toArray(Locale[]::new));
        mMetricsFeatureProvider.action(mContext,
                SettingsEnums.ACTION_GET_SYSTEM_LANGUAGE_POSITION,
                getFirstTranslatedLocalePosition(mUpdatedLocaleInfoList));
        mMetricsFeatureProvider.action(mContext,
                SettingsEnums.ACTION_GET_LANGUAGE_LIST_SIZE, mUpdatedLocaleInfoList.size());
        // Update the Settings application to make things feel more responsive.
        LocaleList.setDefault(localeList);
        // Update the system.
        LocalePicker.updateLocales(localeList);
        updatePreferences();
    }

    protected List<LocaleStore.LocaleInfo> setUpdatedLocaleList(
            LocaleStore.LocaleInfo selectedLocaleInfo, int menuId) {
        mUpdatedLocaleInfoList = localesForPage();
        if (menuId == R.id.move_top || menuId == R.id.move_up || menuId == R.id.move_down) {
            LocaleStore.LocaleInfo saved = selectedLocaleInfo;
            mSelectedLocaleInfo = saved;
            for (int i = 0; i < mUpdatedLocaleInfoList.size(); i++) {
                if (mUpdatedLocaleInfoList.get(i).toString().equals(
                        selectedLocaleInfo.toString())) {
                    mUpdatedLocaleInfoList.remove(i);
                    int toPosition = 0; // menuId is R.id.move_top
                    if (menuId == R.id.move_up) {
                        toPosition = i - 1;
                    } else if (menuId == R.id.move_down) {
                        toPosition = i + 1;
                    }
                    mUpdatedLocaleInfoList.add(toPosition, saved);
                    break;
                }
            }
        } else {
            for (int i = 0; i < mUpdatedLocaleInfoList.size(); i++) {
                if (mUpdatedLocaleInfoList.get(i).toString().equals(
                        selectedLocaleInfo.toString())) {
                    mUpdatedLocaleInfoList.remove(i);
                    break;
                }
            }
        }
        return mUpdatedLocaleInfoList;
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public @NonNull String getPreferenceKey() {
        return KEY_PREFERENCE_USER_PREFERRED_LOCALE_LIST;
    }
}
