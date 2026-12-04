/*
 * Copyright (C) 2015 The Android Open Source Project
 * Copyright (C) 2024-2025 The LineageOS Project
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

package com.android.messaging.ui.conversationlist;

import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ImageButton;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.appcompat.widget.PopupMenu;
import android.view.Menu;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;

import com.android.messaging.R;
import com.android.messaging.ui.UIIntents;
import com.android.messaging.util.Trace;

public class ConversationListActivity extends AbstractConversationListActivity {
    private boolean mSearching;
    private boolean mSearchPillHidden;

    void setSearchPillHidden(boolean hidden) {
        if (mSearchPillHidden == hidden) return;
        mSearchPillHidden = hidden;
        if (!mSearching && !isInConversationListSelectMode()) {
            supportInvalidateOptionsMenu();
        }
    }
    private String mSearchQuery = "";
    private LinearLayout mSearchBar;
    private EditText mSearchField;

    void setSearchMode(final boolean active) {
        if (mSearching == active) {
            return;
        }
        mSearching = active;
        if (!active) {
            if (mSearchField != null) {
                ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                        .hideSoftInputFromWindow(mSearchField.getWindowToken(), 0);
            }
            mSearchQuery = "";
        }
        mConversationListFragment.setConversationSearch(active, mSearchQuery);
        invalidateActionBar();
        supportInvalidateOptionsMenu();
        if (active && mSearchField != null) {
            mSearchField.requestFocus();
            mSearchField.post(() -> {
                if (mSearching && mSearchField != null && mSearchField.isAttachedToWindow()) {
                    ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                            .showSoftInput(mSearchField, InputMethodManager.SHOW_IMPLICIT);
                }
            });
        }
    }

    private void ensureSearchBar(final ActionBar actionBar) {
        if (mSearchBar != null) {
            return;
        }
        final Context context = actionBar.getThemedContext();
        mSearchBar = new LinearLayout(context);
        mSearchBar.setGravity(Gravity.CENTER_VERTICAL);
        mSearchBar.setOrientation(LinearLayout.HORIZONTAL);
        mSearchBar.setForceDarkAllowed(false);
        mSearchField = new EditText(context);
        mSearchField.setSingleLine(true);
        mSearchField.setTextSize(16);
        mSearchField.setHint(R.string.expressive_search_hint);
        mSearchField.setTextColor(getColor(R.color.expressive_heading));
        mSearchField.setHintTextColor(getColor(R.color.expressive_secondary));
        mSearchField.setBackground(null);
        mSearchField.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        mSearchField.setText(mSearchQuery);
        mSearchField.setSelection(mSearchField.length());
        mSearchField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (mSearching) {
                    mSearchQuery = s.toString();
                    mConversationListFragment.setConversationSearch(true, mSearchQuery);
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        mSearchBar.addView(mSearchField, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final ImageButton clear = new ImageButton(context);
        clear.setImageResource(R.drawable.expressive_close);
        clear.setBackgroundResource(android.R.color.transparent);
        clear.setContentDescription(getString(R.string.expressive_clear_search));
        clear.setOnClickListener(v -> mSearchField.setText(""));
        final int size = (int) (48 * getResources().getDisplayMetrics().density + .5f);
        mSearchBar.addView(clear, new LinearLayout.LayoutParams(size, size));
    }

    private void showNavigationMenu() {
        final View anchor = findViewById(androidx.appcompat.R.id.action_bar);
        if (anchor == null) {
            return;
        }
        final PopupMenu popup = new PopupMenu(
                new ContextThemeWrapper(getSupportActionBar().getThemedContext(),
                        R.style.ExpressiveNavigationPopupTheme), anchor, Gravity.START);
        popup.inflate(R.menu.conversation_list_fragment_menu);
        popup.getMenu().removeItem(R.id.action_start_new_conversation);
        final MenuItem blocked = popup.getMenu().findItem(R.id.action_show_blocked_contacts);
        blocked.setVisible(mConversationListFragment.hasBlockedParticipants());
        popup.setOnMenuItemClickListener(this::onOptionsItemSelected);
        popup.show();
    }

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        Trace.beginSection("ConversationListActivity.onCreate");
        setTheme(R.style.ExpressiveMessagingHomeTheme);
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(getColor(R.color.window_background));
        if (savedInstanceState != null) {
            mSearching = savedInstanceState.getBoolean("expressive_search_active");
            mSearchQuery = savedInstanceState.getString("expressive_search_query", "");
            mConversationListFragment = (ConversationListFragment) getSupportFragmentManager()
                    .findFragmentById(android.R.id.content);
        }
        if (mConversationListFragment == null) {
            mConversationListFragment = ConversationListFragment.createConversationListFragment(null);
            getSupportFragmentManager().beginTransaction()
                    .add(android.R.id.content, mConversationListFragment).commit();
        }
        Trace.endSection();
        invalidateActionBar();
    }

    @Override
    protected void updateActionBar(final ActionBar actionBar) {
        super.updateActionBar(actionBar);
        actionBar.setTitle(getString(R.string.app_name));
        actionBar.setDisplayShowHomeEnabled(false);
        actionBar.setDisplayHomeAsUpEnabled(true);
        actionBar.setHomeAsUpIndicator(mSearching ? R.drawable.expressive_back
                : R.drawable.expressive_menu);
        actionBar.setHomeActionContentDescription(mSearching
                ? R.string.expressive_close_search : R.string.expressive_open_menu);
        actionBar.setNavigationMode(ActionBar.NAVIGATION_MODE_STANDARD);
        actionBar.setBackgroundDrawable(new ColorDrawable(getColor(R.color.window_background)));
        actionBar.setDisplayShowTitleEnabled(!mSearching);
        final androidx.appcompat.widget.Toolbar toolbar =
                findViewById(androidx.appcompat.R.id.action_bar);
        if (toolbar != null) {
            toolbar.setContentInsetsRelative(0, toolbar.getContentInsetEnd());
            toolbar.setContentInsetStartWithNavigation(0);
            toolbar.setTitleMarginStart(0);
            final int touchSize = Math.round(48 * getResources().getDisplayMetrics().density);
            for (int i = 0; i < toolbar.getChildCount(); i++) {
                final View child = toolbar.getChildAt(i);
                if (child instanceof ImageButton
                        && android.text.TextUtils.equals(child.getContentDescription(),
                                toolbar.getNavigationContentDescription())) {
                    final ViewGroup.LayoutParams lp = child.getLayoutParams();
                    if (lp.width != touchSize) {
                        lp.width = touchSize;
                        child.setLayoutParams(lp);
                    }
                    break;
                }
            }
        }
        if (mSearching) {
            ensureSearchBar(actionBar);
            actionBar.setCustomView(mSearchBar, new ActionBar.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            actionBar.setDisplayShowCustomEnabled(true);
        } else {
            actionBar.setDisplayShowCustomEnabled(false);
            actionBar.setCustomView((View) null);
            mSearchBar = null;
            mSearchField = null;
        }
        actionBar.show();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mSearching && mConversationListFragment.isAdded()) {
            mConversationListFragment.setConversationSearch(true, mSearchQuery);
        }
    }

    @Override
    protected void onSaveInstanceState(final Bundle state) {
        state.putBoolean("expressive_search_active", mSearching);
        state.putString("expressive_search_query", mSearchQuery);
        super.onSaveInstanceState(state);
    }

    @Override
    public void onResume() {
        super.onResume();
        // Invalidate the menu as items that are based on settings may have changed
        // while not in the app (e.g. Talkback enabled/disable affects new conversation
        // button)
        supportInvalidateOptionsMenu();
    }

    @Override
    public void onBackPressed() {
        if (isInConversationListSelectMode()) {
            exitMultiSelectState();
        } else if (mSearching) {
            setSearchMode(false);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(final Menu menu) {
        if (super.onCreateOptionsMenu(menu)) {
            return true;
        }
        if (!mSearching) {
            getMenuInflater().inflate(R.menu.expressive_conversation_home_menu, menu);
            menu.findItem(R.id.expressive_action_search).setVisible(mSearchPillHidden);
            if (mSearchPillHidden) {
                menu.removeItem(R.id.action_start_new_conversation);
                getMenuInflater().inflate(R.menu.conversation_list_fragment_menu, menu);
                menu.removeItem(R.id.action_start_new_conversation);
                final MenuItem blocked = menu.findItem(R.id.action_show_blocked_contacts);
                blocked.setVisible(mConversationListFragment != null
                        && mConversationListFragment.hasBlockedParticipants());
            }
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull final MenuItem menuItem) {
        if (isInConversationListSelectMode()) {
            return super.onOptionsItemSelected(menuItem);
        }
        int itemId = menuItem.getItemId();
        if (itemId == android.R.id.home) {
            onActionBarHome();
            return true;
        } else if (itemId == R.id.expressive_action_navigation) {
            showNavigationMenu();
            return true;
        } else if (itemId == R.id.expressive_action_search) {
            setSearchMode(true);
            return true;
        } else if (itemId == R.id.action_start_new_conversation) {
            onActionBarStartNewConversation();
            return true;
        } else if (itemId == R.id.action_settings) {
            onActionBarSettings();
            return true;
        } else if (itemId == R.id.action_show_archived) {
            onActionBarArchived();
            return true;
        } else if (itemId == R.id.action_show_blocked_contacts) {
            onActionBarBlockedParticipants();
            return true;
        }
        return super.onOptionsItemSelected(menuItem);
    }

    @Override
    public void onActionBarHome() {
        if (isInConversationListSelectMode()) {
            exitMultiSelectState();
        } else if (mSearching) {
            setSearchMode(false);
        } else {
            showNavigationMenu();
        }
    }

    public void onActionBarStartNewConversation() {
        UIIntents.get().launchCreateNewConversationActivity(this, null);
    }

    public void onActionBarSettings() {
        UIIntents.get().launchSettingsActivity(this);
    }

    public void onActionBarBlockedParticipants() {
        UIIntents.get().launchBlockedParticipantsActivity(this);
    }

    public void onActionBarArchived() {
        UIIntents.get().launchArchivedConversationsActivity(this);
    }

    @Override
    public boolean isSwipeAnimatable() {
        return !isInConversationListSelectMode();
    }

    @Override
    public void onWindowFocusChanged(final boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // When the screen is turned on, the last used activity gets resumed, but it gets
        // window focus only after the lock screen is unlocked.
        if (hasFocus && mConversationListFragment != null && mConversationListFragment.getView() != null) {
            mConversationListFragment.setScrolledToNewestConversationIfNeeded();
        }
    }
}
