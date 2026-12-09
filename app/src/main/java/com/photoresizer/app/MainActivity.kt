<?xml version="1.0" encoding="utf-8"?>
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:id="@+id/main"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="#FFFFFF">

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:background="#FFFFFF"
        android:orientation="vertical">

        <!-- Top AdMob Banner Area -->
        <FrameLayout
            android:id="@+id/adContainer"
            android:layout_width="match_parent"
            android:layout_height="52dp"
            android:background="#F1F5F9" />

        <!-- Colored App Name Header -->
        <LinearLayout
            android:id="@+id/headerBar"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:background="#1E40AF"
            android:elevation="4dp"
            android:gravity="center_vertical"
            android:orientation="horizontal"
            android:paddingHorizontal="12dp"
            android:paddingVertical="8dp">

            <ImageView
                android:layout_width="30dp"
                android:layout_height="30dp"
                android:src="@drawable/ic_app_logo" />

            <TextView
                android:id="@+id/tvTitle"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_marginStart="8dp"
                android:layout_weight="1"
                android:lineSpacingMultiplier="0.95"
                android:maxLines="2"
                android:text="𝐏𝐡𝐨𝐭𝐨 𝐑𝐞𝐬𝐢𝐳𝐞𝐫 / फोटो रिसाइज़र"
                android:textColor="#FFFFFF"
                android:textSize="14sp" />

            <com.google.android.material.button.MaterialButton
                android:id="@+id/btnLangPick"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:backgroundTint="#FFFFFF"
                android:insetTop="0dp"
                android:insetBottom="0dp"
                android:lineSpacingMultiplier="0.9"
                android:maxLines="2"
                android:minHeight="38dp"
                android:minWidth="0dp"
                android:paddingHorizontal="10dp"
                android:paddingVertical="4dp"
                android:text="🌐 𝐋𝐚𝐧𝐠𝐮𝐚𝐠𝐞 ▾&#10;𝐄𝐍 + 𝐇𝐈"
                android:textColor="#1E3A8A"
                android:textSize="10.5sp"
                app:cornerRadius="18dp" />
        </LinearLayout>

        <!-- Colored Sub-Header Row with 3D Action Buttons -->
        <LinearLayout
            android:id="@+id/actionSubBar"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:background="#DBEAFE"
            android:elevation="2dp"
            android:orientation="horizontal"
            android:paddingHorizontal="8dp"
            android:paddingVertical="8dp">

            <LinearLayout
                android:id="@+id/btnGallery"
                android:layout_width="0dp"
                android:layout_height="46dp"
                android:layout_marginEnd="6dp"
                android:layout_weight="0.85"
                android:background="@drawable/bg_3d_blue"
                android:clickable="true"
                android:focusable="true"
                android:gravity="center"
                android:orientation="horizontal"
                android:paddingHorizontal="6dp">

                <ImageView
                    android:layout_width="20dp"
                    android:layout_height="20dp"
                    android:src="@drawable/ic_3d_gallery" />

                <TextView
                    android:id="@+id/tvBtnGallery"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_marginStart="5dp"
                    android:gravity="center"
                    android:lineSpacingMultiplier="0.95"
                    android:maxLines="2"
                    android:text="𝐆𝐚𝐥𝐥𝐞𝐫𝐲&#10;गैलरी"
                    android:textColor="#FFFFFF"
                    android:textSize="11.5sp" />
            </LinearLayout>

            <LinearLayout
                android:id="@+id/btnCamera"
                android:layout_width="0dp"
                android:layout_height="46dp"
                android:layout_marginEnd="6dp"
                android:layout_weight="0.85"
                android:background="@drawable/bg_3d_blue"
                android:clickable="true"
                android:focusable="true"
                android:gravity="center"
                android:orientation="horizontal"
                android:paddingHorizontal="6dp">

                <ImageView
                    android:layout_width="20dp"
                    android:layout_height="20dp"
                    android:src="@drawable/ic_3d_camera" />

                <TextView
                    android:id="@+id/tvBtnCamera"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_marginStart="5dp"
                    android:gravity="center"
                    android:lineSpacingMultiplier="0.95"
                    android:maxLines="2"
                    android:text="𝐂𝐚𝐦𝐞𝐫𝐚&#10;कैमरा"
                    android:textColor="#FFFFFF"
                    android:textSize="11.5sp" />
            </LinearLayout>

            <LinearLayout
                android:id="@+id/btnBgStudio"
                android:layout_width="0dp"
                android:layout_height="46dp"
                android:layout_weight="1.35"
                android:background="@drawable/bg_3d_purple"
                android:clickable="true"
                android:focusable="true"
                android:gravity="center"
                android:orientation="horizontal"
                android:paddingHorizontal="6dp">

                <ImageView
                    android:layout_width="20dp"
                    android:layout_height="20dp"
                    android:src="@drawable/ic_3d_magic" />

                <TextView
                    android:id="@+id/tvBtnBgStudio"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_marginStart="5dp"
                    android:gravity="center"
                    android:lineSpacingMultiplier="0.95"
                    android:maxLines="2"
                    android:text="𝐁𝐚𝐜𝐤𝐠𝐫𝐨𝐮𝐧𝐝 𝐑𝐞𝐦𝐨𝐯𝐞&#10;बैकग्राउंड रिमूव"
                    android:textColor="#FFFFFF"
                    android:textSize="11sp" />
            </LinearLayout>
        </LinearLayout>

        <!-- Pure White Photo Stage -->
        <FrameLayout
            android:id="@+id/flStage"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1"
            android:background="#FFFFFF"
            android:clipChildren="true">

            <!-- 8-Side Cropper (Visible Blue Borders on White BG) -->
            <com.canhub.cropper.CropImageView
                android:id="@+id/cropImageView"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:background="#FFFFFF"
                android:visibility="gone"
                app:cropBackgroundColor="#440F172A"
                app:cropBorderCornerColor="#1E3A8A"
                app:cropBorderCornerThickness="3dp"
                app:cropBorderLineColor="#2563EB"
                app:cropBorderLineThickness="2dp"
                app:cropGuidelines="on"
                app:cropGuidelinesColor="#662563EB" />

            <!-- Smooth Live Rotation Preview -->
            <ImageView
                android:id="@+id/ivLiveRotate"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:background="#FFFFFF"
                android:scaleType="fitCenter"
                android:visibility="gone" />

            <!-- No-Crop Zoomable Preview -->
            <FrameLayout
                android:id="@+id/flNoCropContainer"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:background="#FFFFFF"
                android:clipChildren="true"
                android:visibility="gone">

                <ImageView
                    android:id="@+id/ivFullPreview"
                    android:layout_width="match_parent"
                    android:layout_height="match_parent"
                    android:scaleType="fitCenter" />
            </FrameLayout>

            <!-- White Empty Placeholder -->
            <LinearLayout
                android:id="@+id/layoutPlaceholder"
                android:layout_width="match_parent"
                android:layout_height="match_parent"
                android:background="#FFFFFF"
                android:gravity="center"
                android:orientation="vertical"
                android:padding="18dp">

                <ImageView
                    android:layout_width="72dp"
                    android:layout_height="72dp"
                    android:src="@drawable/ic_3d_gallery" />

                <TextView
                    android:id="@+id/tvUploadHint"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="10dp"
                    android:gravity="center"
                    android:text="𝐏𝐡𝐨𝐭𝐨 𝐔𝐩𝐥𝐨𝐚𝐝&#10;फोटो अपलोड"
                    android:textColor="#0F172A"
                    android:textSize="17sp" />

                <LinearLayout
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="14dp"
                    android:orientation="horizontal">

                    <com.google.android.material.button.MaterialButton
                        android:id="@+id/btnPickGalleryEmpty"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_marginEnd="10dp"
                        android:lineSpacingMultiplier="0.95"
                        android:maxLines="2"
                        android:minHeight="50dp"
                        android:text="𝐆𝐚𝐥𝐥𝐞𝐫𝐲&#10;गैलरी"
                        android:textSize="12sp" />

                    <com.google.android.material.button.MaterialButton
                        android:id="@+id/btnCaptureCameraEmpty"
                        style="?attr/materialButtonOutlinedStyle"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:lineSpacingMultiplier="0.95"
                        android:maxLines="2"
                        android:minHeight="50dp"
                        android:text="𝐂𝐚𝐦𝐞𝐫𝐚&#10;कैमरा"
                        android:textColor="#1E3A8A"
                        android:textSize="12sp" />
                </LinearLayout>
            </LinearLayout>
        </FrameLayout>

        <!-- 1%-Step Zoom (1% to 500%) & Smooth Rotate Slider Strip -->
        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:background="@drawable/bg_3d_card"
            android:gravity="center_vertical"
            android:orientation="horizontal"
            android:paddingHorizontal="8dp"
            android:paddingVertical="5dp">

            <TextView
                android:id="@+id/btnZoomOut"
                android:layout_width="32dp"
                android:layout_height="30dp"
                android:background="@drawable/bg_3d_blue"
                android:clickable="true"
                android:focusable="true"
                android:gravity="center"
                android:text="−"
                android:textColor="#FFFFFF"
                android:textSize="17sp"
                android:textStyle="bold" />

            <TextView
                android:id="@+id/tvZoomVal"
                android:layout_width="48dp"
                android:layout_height="wrap_content"
                android:clickable="true"
                android:focusable="true"
                android:gravity="center"
                android:text="100%"
                android:textColor="#0F172A"
                android:textSize="12.5sp"
                android:textStyle="bold" />

            <TextView
                android:id="@+id/btnZoomIn"
                android:layout_width="32dp"
                android:layout_height="30dp"
                android:background="@drawable/bg_3d_blue"
                android:clickable="true"
                android:focusable="true"
                android:gravity="center"
                android:text="+"
                android:textColor="#FFFFFF"
                android:textSize="17sp"
                android:textStyle="bold" />

            <TextView
                android:id="@+id/tvAngleVal"
                android:layout_width="46dp"
                android:layout_height="wrap_content"
                android:layout_marginStart="4dp"
                android:gravity="center"
                android:text="0°"
                android:textColor="#0F172A"
                android:textSize="12.5sp"
                android:textStyle="bold" />

            <SeekBar
                android:id="@+id/seekRotate"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_weight="1"
                android:max="360"
                android:progress="180" />

            <TextView
                android:id="@+id/btnRotate90"
                android:layout_width="38dp"
                android:layout_height="30dp"
                android:background="@drawable/bg_3d_teal"
                android:clickable="true"
                android:focusable="true"
                android:gravity="center"
                android:text="90°"
                android:textColor="#FFFFFF"
                android:textSize="12sp"
                android:textStyle="bold" />
        </LinearLayout>

        <!-- Keyboard-Safe White Controls -->
        <ScrollView
            android:id="@+id/scrollControls"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:background="#FFFFFF"
            android:fillViewport="true">

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:background="#FFFFFF"
                android:orientation="vertical"
                android:paddingHorizontal="10dp"
                android:paddingTop="6dp"
                android:paddingBottom="10dp">

                <!-- 2 Clean Modes: Crop | Size (px, cm, mm, inch) -->
                <com.google.android.material.button.MaterialButtonToggleGroup
                    android:id="@+id/toggleCropMode"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    app:checkedButton="@id/btnModeCrop"
                    app:selectionRequired="true"
                    app:singleSelection="true">

                    <com.google.android.material.button.MaterialButton
                        android:id="@+id/btnModeCrop"
                        style="?attr/materialButtonOutlinedStyle"
                        android:layout_width="0dp"
                        android:layout_height="46dp"
                        android:layout_weight="1"
                        android:insetTop="0dp"
                        android:insetBottom="0dp"
                        android:paddingHorizontal="6dp"
                        android:text="𝐂𝐫𝐨𝐩 / क्रॉप"
                        android:textSize="12.5sp" />

                    <com.google.android.material.button.MaterialButton
                        android:id="@+id/btnModeSize"
                        style="?attr/materialButtonOutlinedStyle"
                        android:layout_width="0dp"
                        android:layout_height="46dp"
                        android:layout_weight="1"
                        android:insetTop="0dp"
                        android:insetBottom="0dp"
                        android:paddingHorizontal="6dp"
                        android:text="𝐒𝐢𝐳𝐞 / साइज़ (px,cm,mm,in)"
                        android:textSize="12sp" />
                </com.google.android.material.button.MaterialButtonToggleGroup>

                <!-- Size Panel: Units (px | cm | mm | inch) + Crop ON/OFF + Width x Height -->
                <LinearLayout
                    android:id="@+id/layoutSizePanel"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:orientation="vertical"
                    android:visibility="gone">

                    <HorizontalScrollView
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="6dp"
                        android:scrollbars="none">

                        <LinearLayout
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:gravity="center_vertical"
                            android:orientation="horizontal">

                            <com.google.android.material.chip.Chip
                                android:id="@+id/chipPx"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:layout_marginEnd="5dp"
                                android:text="𝐩𝐱"
                                android:textSize="13sp" />

                            <com.google.android.material.chip.Chip
                                android:id="@+id/chipCm"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:layout_marginEnd="5dp"
                                android:text="𝐜𝐦"
                                android:textSize="13sp" />

                            <com.google.android.material.chip.Chip
                                android:id="@+id/chipMm"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:layout_marginEnd="5dp"
                                android:text="𝐦𝐦"
                                android:textSize="13sp" />

                            <com.google.android.material.chip.Chip
                                android:id="@+id/chipInch"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:layout_marginEnd="8dp"
                                android:text="𝐢𝐧𝐜𝐡"
                                android:textSize="13sp" />

                            <com.google.android.material.chip.Chip
                                android:id="@+id/chipCropInSize"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:text="𝐂𝐫𝐨𝐩: 𝐎𝐍 / क्रॉप चालू"
                                android:textSize="12sp" />
                        </LinearLayout>
                    </HorizontalScrollView>

                    <LinearLayout
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="4dp"
                        android:gravity="center_vertical"
                        android:orientation="horizontal">

                        <EditText
                            android:id="@+id/etWidth"
                            android:layout_width="0dp"
                            android:layout_height="40dp"
                            android:layout_weight="1"
                            android:background="@android:drawable/edit_text"
                            android:hint="𝐖𝐢𝐝𝐭𝐡 / चौड़ाई"
                            android:inputType="numberDecimal"
                            android:paddingHorizontal="8dp"
                            android:text="1080"
                            android:textSize="13.5sp" />

                        <TextView
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:paddingHorizontal="6dp"
                            android:text="×"
                            android:textColor="#0F172A"
                            android:textSize="17sp"
                            android:textStyle="bold" />

                        <EditText
                            android:id="@+id/etHeight"
                            android:layout_width="0dp"
                            android:layout_height="40dp"
                            android:layout_weight="1"
                            android:background="@android:drawable/edit_text"
                            android:hint="𝐇𝐞𝐢𝐠𝐡𝐭 / लंबाई"
                            android:inputType="numberDecimal"
                            android:paddingHorizontal="8dp"
                            android:text="1920"
                            android:textSize="13.5sp" />
                    </LinearLayout>
                </LinearLayout>

                <!-- DPI & Target KB Row -->
                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="6dp"
                    android:gravity="center_vertical"
                    android:orientation="horizontal">

                    <TextView
                        android:id="@+id/tvDpiLabel"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:gravity="center"
                        android:lineSpacingMultiplier="0.95"
                        android:maxLines="2"
                        android:text="𝐃𝐏𝐈&#10;डीपीआई"
                        android:textColor="#1E293B"
                        android:textSize="11sp" />

                    <EditText
                        android:id="@+id/etDpi"
                        android:layout_width="56dp"
                        android:layout_height="40dp"
                        android:layout_marginStart="4dp"
                        android:background="@android:drawable/edit_text"
                        android:gravity="center"
                        android:inputType="number"
                        android:text="300"
                        android:textSize="14sp" />

                    <TextView
                        android:id="@+id/tvTargetKbLabel"
                        android:layout_width="wrap_content"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="6dp"
                        android:gravity="center"
                        android:lineSpacingMultiplier="0.95"
                        android:maxLines="2"
                        android:text="𝐓𝐚𝐫𝐠𝐞𝐭 𝐊𝐁&#10;साइज़ KB"
                        android:textColor="#1E293B"
                        android:textSize="11sp" />

                    <EditText
                        android:id="@+id/etTargetKb"
                        android:layout_width="56dp"
                        android:layout_height="40dp"
                        android:layout_marginStart="4dp"
                        android:background="@android:drawable/edit_text"
                        android:gravity="center"
                        android:inputType="number"
                        android:text="50"
                        android:textSize="14sp" />

                    <HorizontalScrollView
                        android:layout_width="0dp"
                        android:layout_height="wrap_content"
                        android:layout_marginStart="4dp"
                        android:layout_weight="1"
                        android:scrollbars="none">

                        <LinearLayout
                            android:layout_width="wrap_content"
                            android:layout_height="wrap_content"
                            android:orientation="horizontal">

                            <com.google.android.material.chip.Chip
                                android:id="@+id/chip20kb"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:layout_marginEnd="4dp"
                                android:text="20K"
                                android:textSize="12.5sp" />

                            <com.google.android.material.chip.Chip
                                android:id="@+id/chip50kb"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:layout_marginEnd="4dp"
                                android:text="50K"
                                android:textSize="12.5sp" />

                            <com.google.android.material.chip.Chip
                                android:id="@+id/chip100kb"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:layout_marginEnd="4dp"
                                android:text="100K"
                                android:textSize="12.5sp" />

                            <com.google.android.material.chip.Chip
                                android:id="@+id/chip200kb"
                                android:layout_width="wrap_content"
                                android:layout_height="wrap_content"
                                android:text="200K"
                                android:textSize="12.5sp" />
                        </LinearLayout>
                    </HorizontalScrollView>
                </LinearLayout>

                <!-- 3D Save Buttons (Bigger & Clearer Dual Language) -->
                <LinearLayout
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:layout_marginTop="8dp"
                    android:orientation="horizontal">

                    <TextView
                        android:id="@+id/btnSaveJpg"
                        android:layout_width="0dp"
                        android:layout_height="52dp"
                        android:layout_marginEnd="6dp"
                        android:layout_weight="1"
                        android:background="@drawable/bg_3d_blue"
                        android:clickable="true"
                        android:focusable="true"
                        android:gravity="center"
                        android:lineSpacingMultiplier="0.95"
                        android:maxLines="2"
                        android:text="𝐒𝐚𝐯𝐞 𝐉𝐏𝐆&#10;JPG सेव"
                        android:textColor="#FFFFFF"
                        android:textSize="13.5sp" />

                    <TextView
                        android:id="@+id/btnSavePdf"
                        android:layout_width="0dp"
                        android:layout_height="52dp"
                        android:layout_marginStart="6dp"
                        android:layout_weight="1"
                        android:background="@drawable/bg_3d_teal"
                        android:clickable="true"
                        android:focusable="true"
                        android:gravity="center"
                        android:lineSpacingMultiplier="0.95"
                        android:maxLines="2"
                        android:text="𝐒𝐚𝐯𝐞 𝐏𝐃𝐅&#10;PDF सेव"
                        android:textColor="#FFFFFF"
                        android:textSize="13.5sp" />
                </LinearLayout>
            </LinearLayout>
        </ScrollView>
    </LinearLayout>

    <!-- Progress Overlay -->
    <FrameLayout
        android:id="@+id/progressOverlay"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:background="#80000000"
        android:clickable="true"
        android:focusable="true"
        android:visibility="gone">

        <LinearLayout
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_gravity="center"
            android:background="@drawable/bg_3d_card"
            android:gravity="center"
            android:orientation="vertical"
            android:padding="22dp">

            <ProgressBar
                android:layout_width="wrap_content"
                android:layout_height="wrap_content" />

            <TextView
                android:id="@+id/tvProgressMsg"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_marginTop="10dp"
                android:gravity="center"
                android:text="𝐏𝐫𝐨𝐜𝐞𝐬𝐬𝐢𝐧𝐠...&#10;कृपया प्रतीक्षा करें..."
                android:textColor="#0F172A"
                android:textSize="13.5sp" />
        </LinearLayout>
    </FrameLayout>

</FrameLayout>
