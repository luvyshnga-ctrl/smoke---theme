package com.smoke.theme;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private final List<ResolveInfo> apps = new ArrayList<>();
    private final List<ResolveInfo> pinned = new ArrayList<>();
    private SharedPreferences prefs;
    private LinearLayout home;
    private LinearLayout drawer;
    private GridView pinnedGrid;
    private GridView allGrid;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("smoke", MODE_PRIVATE);

        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        ImageView smoke = new ImageView(this);
        smoke.setImageResource(R.drawable.smoke);
        smoke.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(smoke);

        home = column();
        home.setPadding(dp(16), dp(48), dp(16), dp(16));
        home.addView(clock("HH:mm", "h:mm", 88));
        home.addView(clock("EEEE d MMMM", "EEEE d MMMM", 16));
        pinnedGrid = grid();
        pinnedGrid.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams fill = new LinearLayout.LayoutParams(-1, 0, 1);
        fill.topMargin = dp(32);
        home.addView(pinnedGrid, fill);
        home.addView(button("All apps", v -> showDrawer(true)));
        home.addView(dock());
        home.setOnLongClickListener(v -> { options(); return true; });
        root.addView(home);

        drawer = column();
        drawer.setBackgroundColor(Color.argb(238, 5, 5, 5));
        drawer.setPadding(dp(16), dp(24), dp(16), 0);
        drawer.addView(button("Close", v -> showDrawer(false)));
        allGrid = grid();
        drawer.addView(allGrid, new LinearLayout.LayoutParams(-1, 0, 1));
        drawer.setVisibility(View.GONE);
        root.addView(drawer);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        showDrawer(false);
    }

    @Override
    public void onBackPressed() {
        showDrawer(false);
    }

    private void showDrawer(boolean show) {
        drawer.setVisibility(show ? View.VISIBLE : View.GONE);
        home.setVisibility(show ? View.GONE : View.VISIBLE);
    }

    private void loadApps() {
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        apps.clear();
        apps.addAll(getPackageManager().queryIntentActivities(query, 0));
        Collections.sort(apps, new ResolveInfo.DisplayNameComparator(getPackageManager()));
        Set<String> saved = prefs.getStringSet("pinned", new HashSet<>());
        pinned.clear();
        for (ResolveInfo app : apps) {
            if (saved.contains(key(app))) pinned.add(app);
        }
        allGrid.setAdapter(new AppAdapter(apps));
        pinnedGrid.setAdapter(new AppAdapter(pinned));
    }

    private String key(ResolveInfo app) {
        return app.activityInfo.packageName + "/" + app.activityInfo.name;
    }

    private void togglePin(ResolveInfo app) {
        Set<String> saved = new HashSet<>(prefs.getStringSet("pinned", new HashSet<>()));
        boolean removed = saved.remove(key(app));
        if (!removed) {
            if (pinned.size() >= 8) {
                toast("Home holds 8 apps. Hold one to remove it.");
                return;
            }
            saved.add(key(app));
        }
        prefs.edit().putStringSet("pinned", saved).apply();
        toast(removed ? "Removed from home" : "Added to home");
        loadApps();
    }

    private class AppAdapter extends BaseAdapter {
        private final List<ResolveInfo> list;
        AppAdapter(List<ResolveInfo> list) { this.list = list; }
        public int getCount() { return list.size(); }
        public Object getItem(int i) { return list.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int i, View old, ViewGroup parent) {
            ResolveInfo app = list.get(i);
            LinearLayout cell = column();
            cell.addView(icon(app.loadIcon(getPackageManager())));
            TextView name = text(app.loadLabel(getPackageManager()).toString(), 12);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            cell.addView(name);
            cell.setOnClickListener(v -> open(new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(new ComponentName(app.activityInfo.packageName, app.activityInfo.name))));
            cell.setOnLongClickListener(v -> { togglePin(app); return true; });
            return cell;
        }
    }

    /** Any app's icon, drained of colour, on a round black base. */
    private ImageView icon(Drawable source) {
        ImageView view = new ImageView(this);
        Drawable copy = source.mutate();
        ColorMatrix grey = new ColorMatrix();
        grey.setSaturation(0);
        copy.setColorFilter(new ColorMatrixColorFilter(grey));
        view.setImageDrawable(copy);
        GradientDrawable base = new GradientDrawable();
        base.setShape(GradientDrawable.OVAL);
        base.setColor(Color.argb(200, 18, 18, 18));
        base.setStroke(dp(1), Color.rgb(44, 44, 44));
        view.setBackground(base);
        view.setPadding(dp(11), dp(11), dp(11), dp(11));
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(60), dp(60)));
        return view;
    }

    private LinearLayout dock() {
        LinearLayout dock = new LinearLayout(this);
        Intent[] intents = {
            new Intent(Intent.ACTION_DIAL),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER),
            new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        };
        String[] names = {"Phone", "Messages", "Browser", "Camera"};
        for (int i = 0; i < intents.length; i++) {
            Intent intent = intents[i];
            TextView item = button(names[i], v -> open(intent));
            dock.addView(item, new LinearLayout.LayoutParams(0, dp(64), 1));
        }
        return dock;
    }

    private void options() {
        String[] items = {"Put smoke on lock screen and wallpaper", "Choose default home app"};
        new AlertDialog.Builder(this).setItems(items, (d, which) -> {
            if (which == 0) setWallpapers();
            else open(new Intent(Settings.ACTION_HOME_SETTINGS));
        }).show();
    }

    private void setWallpapers() {
        new Thread(() -> {
            String message = "Wallpaper set";
            try {
                Bitmap bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.smoke);
                WallpaperManager manager = WallpaperManager.getInstance(this);
                if (Build.VERSION.SDK_INT >= 24) {
                    manager.setBitmap(bitmap, null, true,
                            WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
                }
            } catch (Exception e) {
                message = "Could not set the wallpaper";
            }
            String result = message;
            runOnUiThread(() -> toast(result));
        }).start();
    }

    private void open(Intent intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            toast("No app found for this");
        }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        return column;
    }

    private GridView grid() {
        GridView grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(20));
        return grid;
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(Color.rgb(237, 237, 237));
        view.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private TextView button(String label, View.OnClickListener action) {
        TextView view = text(label, 14);
        view.setPadding(dp(12), dp(14), dp(12), dp(14));
        view.setOnClickListener(action);
        return view;
    }

    private TextClock clock(String format24, String format12, int size) {
        TextClock view = new TextClock(this);
        view.setFormat24Hour(format24);
        view.setFormat12Hour(format12);
        view.setTextSize(size);
        view.setTextColor(Color.rgb(237, 237, 237));
        view.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
