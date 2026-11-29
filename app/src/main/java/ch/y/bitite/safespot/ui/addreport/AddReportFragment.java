package ch.y.bitite.safespot.ui.addreport;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.gms.maps.model.LatLng;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ch.y.bitite.safespot.R;
import ch.y.bitite.safespot.databinding.FragmentAddReportBinding;
import ch.y.bitite.safespot.utils.buttonhelper.AddReportButtonHelper;
import ch.y.bitite.safespot.utils.LocationHelper;
import ch.y.bitite.safespot.viewmodel.AddReportViewModel;
import dagger.hilt.android.AndroidEntryPoint;

/**
 * Fragment for adding a new report.
 * This fragment allows the user to enter a description, select an image, and submit a new report.
 */
@AndroidEntryPoint
public class AddReportFragment extends Fragment implements LocationHelper.LocationCallback, AddReportButtonHelper.AddReportButtonCallback {

    private EditText editTextDescription;
    private TextView textViewCurrentAddress;
    private EditText editTextStreet;
    private EditText editTextNumber;
    private EditText editTextPostalCode;
    private EditText editTextCity;
    private LinearLayout manualAddressLayout;
    private RadioGroup locationRadioGroup;
    private RadioButton radioCurrentLocation;
    private RadioButton radioManualAddress;
    private LocationHelper locationHelper;
    private static final String TAG = "AddReportFragment";
    private boolean isLocationRequested = false;
    private static final String KEY_DESCRIPTION = "description";

    private ImageView imageView;
    private Uri selectedImageUri = null;
    private FragmentAddReportBinding binding;
    private AddReportViewModel addReportViewModel;
    private boolean isCurrentLocationSelected = true;
    // New variables for voice memo
    private RadioGroup descriptionRadioGroup;
    private RadioButton radioTextDescription;
    private RadioButton radioVoiceDescription;
    private LinearLayout voiceMemoLayout;
    private Button buttonRecord;
    private TextView textViewRecordingStatus;
    private MediaRecorder mediaRecorder;
    private String audioFilePath;
    private boolean isRecording = false;
    private boolean isVoiceDescriptionSelected = false;

    // New variables for date and time
    private TextView textViewDateTime;
    private Calendar selectedDateTime = Calendar.getInstance();
    // Background thread for Geocoder calls, and main-thread handler to publish their results.
    private final ExecutorService geocodingExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Context appContext;

    /**
     * Called to have the fragment instantiate its user interface view.
     */
    @SuppressLint("MissingInflatedId")
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentAddReportBinding.inflate(inflater, container, false);
        appContext = requireContext().getApplicationContext();
        View view = binding.getRoot();

        editTextDescription = binding.editTextDescription;
        textViewCurrentAddress = binding.textViewCurrentAddress;
        editTextStreet = binding.editTextStreet;
        editTextNumber = binding.editTextNumber;
        editTextPostalCode = binding.editTextPostalCode;
        editTextCity = binding.editTextCity;
        manualAddressLayout = binding.manualAddressLayout;
        locationRadioGroup = binding.locationRadioGroup;
        radioCurrentLocation = binding.radioCurrentLocation;
        radioManualAddress = binding.radioManualAddress;
        textViewDateTime = binding.textViewDateTime;

        locationHelper = new LocationHelper(this, this);
        AddReportButtonHelper buttonHelper = new AddReportButtonHelper(view, this);
        buttonHelper.setupAddReportButtonListeners();
        imageView = binding.imageView;
        ImageView imageAddImage = binding.imageView;
        imageAddImage.setOnClickListener(v -> choosePhotoSource());

        if (savedInstanceState != null) {
            editTextDescription.setText(savedInstanceState.getString(KEY_DESCRIPTION));
        }

        // RadioGroup listener
        locationRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radioCurrentLocation) {
                onCurrentLocationSelected();
            } else if (checkedId == R.id.radioManualAddress) {
                onManualAddressSelected();
            }
        });

        // New code for voice memo
        descriptionRadioGroup = binding.descriptionRadioGroup;
        radioTextDescription = binding.radioTextDescription;
        radioVoiceDescription = binding.radioVoiceDescription;
        voiceMemoLayout = binding.voiceMemoLayout;
        buttonRecord = binding.buttonRecord;
        textViewRecordingStatus = binding.textViewRecordingStatus;

        descriptionRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radioTextDescription) {
                onTextDescriptionSelected();
            } else if (checkedId == R.id.radioVoiceDescription) {
                onVoiceDescriptionSelected();
            }
        });

        buttonRecord.setOnClickListener(v -> {
            if (isRecording) {
                stopRecording();
            } else {
                startRecording();
            }
        });

        // Date and time
        updateDateTimeTextView();
        textViewDateTime.setOnClickListener(v -> showDateTimePicker());

        return view;
    }

    /**
     * Called immediately after onCreateView() has returned.
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        addReportViewModel = new ViewModelProvider(requireActivity()).get(AddReportViewModel.class);

        if (!isLocationRequested) {
            // Request a fresh, accurate location
            locationHelper.checkLocationPermissions();
            isLocationRequested = true;
        }
    }

    /**
     * Called to ask the fragment to save its current dynamic state.
     */
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_DESCRIPTION, editTextDescription.getText().toString());
    }

    /**
     * Called when a new location is available.
     */
    @Override
    public void onLocationResult(LatLng location) {
        if (location != null) {
            addReportViewModel.setLocation(location);
            Log.d(TAG, "Latitude: " + location.latitude + " Longitude: " + location.longitude);
            if (isCurrentLocationSelected) {
                updateCurrentAddressTextView(location);
            }
        } else {
            // No position: keep it empty so the report cannot be sent from (0, 0) in the Gulf of Guinea.
            addReportViewModel.setLocation(null);
            // Location is null, handle this case (e.g., display a message)
            Toast.makeText(getContext(), R.string.msg_enable_location_services, Toast.LENGTH_LONG).show();
            Log.w(TAG, "Location is null");
        }
    }

    /**
     * Called when the "Current Location" radio button is selected.
     */
    private void onCurrentLocationSelected() {
        manualAddressLayout.setVisibility(View.GONE);
        textViewCurrentAddress.setVisibility(View.VISIBLE);
        isCurrentLocationSelected = true;
        locationHelper.checkLocationPermissions();
    }

    /**
     * Called when the "Manual Address" radio button is selected.
     */
    private void onManualAddressSelected() {
        manualAddressLayout.setVisibility(View.VISIBLE);
        textViewCurrentAddress.setVisibility(View.GONE);
        isCurrentLocationSelected = false;
    }

    /**
     * Checks if the app has permission to accessthe gallery and opens it if it does.
     */

    private void checkPermissionAndOpenGallery() {
        if (ContextCompat.checkSelfPermission(requireContext(), imagePermission()) != PackageManager.PERMISSION_GRANTED) {
            imagePermissionLauncher.launch(imagePermission());
        } else {
            openGallery();
        }
    }

    /**
     * READ_MEDIA_IMAGES only exists on Android 13+; older versions use READ_EXTERNAL_STORAGE
     * (requesting READ_MEDIA_IMAGES there was always denied, so no picture could be added).
     */
    private static String imagePermission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    // Permission requests registered on the fragment itself: with ActivityCompat.requestPermissions(activity)
    // the result went to the activity and this fragment never reacted to it.
    private final ActivityResultLauncher<String> imagePermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    openGallery();
                } else {
                    Toast.makeText(getContext(), R.string.permission_denied_read_media_images, Toast.LENGTH_SHORT).show();
                }
            });

    /**
     * Lets the user take a photo with the camera or pick one from the gallery.
     */
    private void choosePhotoSource() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.add_photo)
                .setItems(new CharSequence[]{getString(R.string.take_photo), getString(R.string.choose_from_gallery)}, (dialog, which) -> {
                    if (which == 0) {
                        checkPermissionAndOpenCamera();
                    } else {
                        checkPermissionAndOpenGallery();
                    }
                })
                .show();
    }

    // The app declares CAMERA, so Android requires it to be granted before ACTION_IMAGE_CAPTURE.
    private void checkPermissionAndOpenCamera() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    openCamera();
                } else {
                    Toast.makeText(getContext(), R.string.permission_denied_camera, Toast.LENGTH_SHORT).show();
                }
            });

    /** Photo written by the camera app into the cache, shared through the FileProvider. */
    private Uri pendingCameraUri;

    private void openCamera() {
        File folder = new File(requireContext().getCacheDir(), "camera");
        if (!folder.exists() && !folder.mkdirs()) {
            Toast.makeText(getContext(), R.string.error_reading_image, Toast.LENGTH_SHORT).show();
            return;
        }
        File photo = new File(folder, "photo_" + System.currentTimeMillis() + ".jpg");
        pendingCameraUri = FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".fileprovider", photo);
        takePictureLauncher.launch(pendingCameraUri);
    }

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), saved -> {
                if (Boolean.TRUE.equals(saved) && pendingCameraUri != null && binding != null) {
                    selectedImageUri = pendingCameraUri;
                    imageView.setImageURI(selectedImageUri);
                }
            });

    private final ActivityResultLauncher<String> audioPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    startRecording();
                } else {
                    Toast.makeText(getContext(), R.string.permission_denied_record_audio, Toast.LENGTH_SHORT).show();
                }
            });

    /**
     * Opens the gallery to select an image.
     */
    private void openGallery() {
        Intent galleryIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        imagePickerLauncher.launch(galleryIntent);
    }

    /**
     * Adds a new report.
     */
    private void addReport() {
        String description = "";
        if (isVoiceDescriptionSelected) {
            if (audioFilePath == null) {
                Toast.makeText(getContext(), R.string.msg_record_voice_memo, Toast.LENGTH_SHORT).show();
                return;
            }
            if (isRecording) {
                stopRecording();
            }
            addReportViewModel.setAudioFilePath(audioFilePath);
            // The ViewModel is shared with the activity: clear what a previous text report left behind.
            addReportViewModel.setDescription("");
        } else {
            description = editTextDescription.getText().toString();
            if (description.isEmpty()) {
                Toast.makeText(getContext(), R.string.msg_fill_description, Toast.LENGTH_SHORT).show();
                return;
            }
            addReportViewModel.setDescription(description);
            // Same reason: do not re-send the voice memo of a previous report.
            addReportViewModel.setAudioFilePath(null);
        }

//        if (selectedImageUri == null) {
//            Toast.makeText(getContext(), "Please upload a picture", Toast.LENGTH_SHORT).show();
//            return;
//        }

        if (radioCurrentLocation.isChecked()) {
            if (addReportViewModel.getLocation().getValue() == null) {
                // Location is null, handle this case (e.g., display a message)
                Toast.makeText(getContext(), R.string.msg_enable_location_services, Toast.LENGTH_LONG).show();
                return;
            }
            submitReport(addReportViewModel.getLocation().getValue());
        } else {
            String street = editTextStreet.getText().toString();
            String number = editTextNumber.getText().toString();
            String postalCode = editTextPostalCode.getText().toString();
            String city = editTextCity.getText().toString();

            if (street.isEmpty() || number.isEmpty() || postalCode.isEmpty() || city.isEmpty()) {
                Toast.makeText(getContext(), R.string.msg_fill_address, Toast.LENGTH_SHORT).show();
                return;
            }
            // Geocoding is a blocking network call: run it off the main thread (it could freeze the UI).
            String query = street + " " + number + ", " + postalCode + " " + city;
            geocodingExecutor.execute(() -> {
                LatLng geocoded = getLocationFromAddress(query);
                runOnUi(() -> {
                    if (geocoded == null) {
                        Toast.makeText(getContext(), R.string.msg_invalid_address, Toast.LENGTH_SHORT).show();
                    } else {
                        submitReport(geocoded);
                    }
                });
            });
        }
    }

    /**
     * Sends the report with the given position and goes back to the map.
     */
    private void submitReport(LatLng location) {
        Date dateTime = selectedDateTime.getTime();
        addReportViewModel.setDateTime(dateTime);
        addReportViewModel.setImageUri(selectedImageUri);
        addReportViewModel.setLocation(location);
        addReportViewModel.addReport();

        NavHostFragment.findNavController(this)
                .navigate(R.id.action_addReportFragement_to_homeFragment);
    }

    /**
     * ActivityResultLauncher for picking an image.
     */
    private final ActivityResultLauncher<Intent> imagePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == Activity.RESULT_OK) {
                            Intent data = result.getData();
                            if (data != null && data.getData() != null) {
                                selectedImageUri = data.getData();
                                imageView.setImageURI(selectedImageUri);
                            }
                        }
                    });

    /**
     * Called when the add report button is clicked.
     */
    @Override
    public void onAddReportClicked() {
        addReport();
    }

    /**
     * Called when the cancel button is clicked.
     */
    @Override
    public void onCancelClicked() {
        getParentFragmentManager().popBackStack();
    }

    /**
     * Called when the view is destroyed.
     */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        locationHelper.stopLocationUpdates();
        // Never leave the microphone open when the screen is closed during a recording.
        releaseRecorder();
        binding = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        geocodingExecutor.shutdownNow();
    }

    /**
     * Gets the LatLng from the given address.
     */
    private LatLng getLocationFromAddress(String query) {
        Geocoder geocoder = new Geocoder(appContext, Locale.getDefault());
        List<Address> addresses;
        try {
            addresses = geocoder.getFromLocationName(query, 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address address = addresses.get(0);
                return new LatLng(address.getLatitude(), address.getLongitude());
            }
        } catch (IOException | IllegalArgumentException e) {
            Log.e(TAG, "Error getting location from address", e);
        }
        return null;
    }

    /**
     * Updates the current address TextView with the given location.
     */
    private void updateCurrentAddressTextView(LatLng location) {
        // Reverse geocoding off the main thread (it was called on the UI thread at every GPS update).
        geocodingExecutor.execute(() -> {
            String addressLine = null;
            try {
                Geocoder geocoder = new Geocoder(appContext, Locale.getDefault());
                List<Address> addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    addressLine = addresses.get(0).getAddressLine(0); // Full address
                }
            } catch (IOException | IllegalArgumentException e) {
                Log.e(TAG, "Error getting address from location", e);
            }
            String result = addressLine;
            runOnUi(() -> {
                if (result != null) {
                    textViewCurrentAddress.setText(result);
                } else {
                    textViewCurrentAddress.setText(R.string.location_unavailable);
                }
            });
        });
    }

    /**
     * Runs an action on the main thread, only if the view still exists (the user may have left the screen).
     */
    private void runOnUi(Runnable action) {
        mainHandler.post(() -> {
            if (binding != null && isAdded()) {
                action.run();
            }
        });
    }

    // New methods for voice memo
    private void onTextDescriptionSelected() {
        editTextDescription.setVisibility(View.VISIBLE);
        voiceMemoLayout.setVisibility(View.GONE);
        isVoiceDescriptionSelected = false;
    }

    private void onVoiceDescriptionSelected() {
        editTextDescription.setVisibility(View.GONE);
        voiceMemoLayout.setVisibility(View.VISIBLE);
        isVoiceDescriptionSelected = true;
    }

    private void startRecording() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            // La permission n'est pas accordée, on la demande
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        } else {
            // La permission est déjà accordée, on peut commencer l'enregistrement
            try {
                mediaRecorder = new MediaRecorder();
                mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
                mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                mediaRecorder.setOutputFile(getOutputFilePath());
                mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                mediaRecorder.prepare();
                mediaRecorder.start();
                isRecording = true;
                buttonRecord.setText(R.string.stop);
                textViewRecordingStatus.setText(R.string.recording);
            } catch (IOException | IllegalStateException e) {
                Log.e(TAG, "startRecording failed", e);
                releaseRecorder();
                audioFilePath = null;
            }
        }
    }

    private void stopRecording() {
        if (mediaRecorder != null) {
            try {
                mediaRecorder.stop();
            } catch (RuntimeException e) {
                // stop() throws when called right after start() (no data recorded): discard the file.
                Log.w(TAG, "stopRecording: recording too short", e);
                audioFilePath = null;
            }
            releaseRecorder();
            buttonRecord.setText(R.string.record);
            textViewRecordingStatus.setText(R.string.not_recording);
        }
    }

    private void releaseRecorder() {
        if (mediaRecorder != null) {
            mediaRecorder.release();
            mediaRecorder = null;
        }
        isRecording = false;
    }

    private String getOutputFilePath() {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        // MPEG-4 container + AAC: .m4a is the right extension (and the one the API serves).
        String fileName = "audio_" + timeStamp + ".m4a";
        File storageDir = requireContext().getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        File audioFile = new File(storageDir, fileName);
        audioFilePath = audioFile.getAbsolutePath();
        return audioFilePath;
    }

    private void updateDateTimeTextView() {
        SimpleDateFormat dateTimeFormat = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
        textViewDateTime.setText(dateTimeFormat.format(selectedDateTime.getTime()));
    }

    private void showDateTimePicker() {
        // Date Picker
        DatePickerDialog datePickerDialog = new DatePickerDialog(
                requireContext(),
                (view, year, monthOfYear, dayOfMonth) -> {
                    selectedDateTime.set(year, monthOfYear, dayOfMonth);
                    showTimePicker();
                },
                selectedDateTime.get(Calendar.YEAR),
                selectedDateTime.get(Calendar.MONTH),
                selectedDateTime.get(Calendar.DAY_OF_MONTH)
        );
        // An incident cannot be in the future (the API refuses it).
        datePickerDialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        datePickerDialog.show();
    }

    private void showTimePicker() {
        // Time Picker
        TimePickerDialog timePickerDialog = new TimePickerDialog(
                requireContext(),
                (view, hourOfDay, minute) -> {
                    selectedDateTime.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    selectedDateTime.set(Calendar.MINUTE, minute);
                    updateDateTimeTextView();
                },
                selectedDateTime.get(Calendar.HOUR_OF_DAY),
                selectedDateTime.get(Calendar.MINUTE),
                true // 24-hour format
        );
        timePickerDialog.show();
    }
}