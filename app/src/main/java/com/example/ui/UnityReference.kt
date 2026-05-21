package com.example.ui

object UnityReference {

    val ATTACHMENT_GUIDE_TEXT = """
        STEP-BY-STEP UNITY HIERARCHY SETUP:
        
        1. CREATE INDIVIDUAL COMPONENTS:
           - Right-click in the Project window and create four C# scripts named exactly:
             'PlayerController.cs', 'WeaponManager.cs', 'CameraEffects.cs', and 'SocialUIManager.cs'.
           
        2. HIERARCHY STRUCTURE:
           - Create a 3D Capsule named 'Player' -> Add a CharacterController component.
           - Add a child Camera to Player named 'MainCamera' (set Transform Position to [0, 0.8, 0]).
           - Add a child 3D Weapon Model directly inside 'MainCamera' (position to bottom-right of viewport).
           - Create an Empty GameObject named 'Managers'. Attachment targets below.
           - Add a Canvas object -> Create TextMeshPro fields for: HUD (Ammo), blinks "● REC" labels, and live chat scroll lists.
        
        3. ATTACHING IN HIERARCHY:
           - Attach 'PlayerController.cs' onto the 'Player' capsule object.
           - Attach 'CameraEffects.cs' onto the 'MainCamera' object.
           - Attach 'WeaponManager.cs' onto the 'Weapon' asset model.
           - Attach 'SocialUIManager.cs' onto 'Canvas' or 'Managers'.
           - Drag target fields (MainCamera, Weapon, Canvas text objects) into the respective script inspector slots.
    """.trimIndent()

    val SCRIPT_PLAYER_CONTROLLER = """
        using System.Collections;
        using UnityEngine;
        
        [RequireComponent(typeof(CharacterController))]
        public class PlayerController : MonoBehaviour
        {
            [Header("Movement Speeds")]
            public float walkSpeed = 5.0f;
            public float sprintSpeed = 8.0f;
            public float crouchSpeed = 2.5f;
            public float slideSpeed = 12.0f;
        
            [Header("Jumping & Physics")]
            public float jumpHeight = 1.5f;
            public float gravity = -9.81f;
        
            [Header("Stances & Offsets")]
            public float standHeight = 2.0f;
            public float crouchHeight = 1.2f;
            public float StanceTransitionSpeed = 10f;
        
            private CharacterController controller;
            private Vector3 velocity;
            private bool isGrounded;
            private float currentSpeed;
            
            // CoD slide state machine
            private bool isSliding;
            private float slideTimer;
            private float slideDuration = 0.8f;
            private Vector3 slideDirection;
        
            private float targetHeight;
            private Vector3 moveVector;
        
            void Start()
            {
                controller = GetComponent<CharacterController>();
                targetHeight = standHeight;
                currentSpeed = walkSpeed;
                Cursor.lockState = CursorLockMode.Locked;
            }
        
            void Update()
            {
                isGrounded = controller.isGrounded;
                if (isGrounded && velocity.y < 0)
                {
                    velocity.y = -2f; // snap down ground
                }
        
                HandleInput();
                HandleMovement();
                ApplyGravity();
            }
        
            void HandleInput()
            {
                // CoD-Style slide triggers: Crouch key pressed while sprinting yields slide
                if (Input.GetKeyDown(KeyCode.LeftControl) && isGrounded)
                {
                    bool isSprintingNow = Input.GetKey(KeyCode.LeftShift) && controller.velocity.magnitude > walkSpeed;
                    if (isSprintingNow && !isSliding)
                    {
                        StartSlide();
                    }
                    else if (isSliding)
                    {
                        SlideCancel(); // Slide click cancelling out of drift
                    }
                    else
                    {
                        ToggleCrouch();
                    }
                }
        
                // Slide cancel with Jump button
                if (Input.GetButtonDown("Jump") && isGrounded)
                {
                    if (isSliding)
                    {
                        SlideCancel(); // Slide Jump Cancelling
                    }
                    else if (!isSliding)
                    {
                        velocity.y = Mathf.Sqrt(jumpHeight * -2f * gravity);
                    }
                }
            }
        
            void StartSlide()
            {
                isSliding = true;
                slideTimer = slideDuration;
                targetHeight = crouchHeight;
                
                // Keep movement vector for sliding momentum
                float x = Input.GetAxis("Horizontal");
                float z = Input.GetAxis("Vertical");
                slideDirection = transform.right * x + transform.forward * z;
                if (slideDirection == Vector3.zero) slideDirection = transform.forward;
                slideDirection = slideDirection.normalized;
            }
        
            void SlideCancel()
            {
                isSliding = false;
                slideTimer = 0;
                targetHeight = standHeight;
                currentSpeed = walkSpeed;
            }
        
            void ToggleCrouch()
            {
                targetHeight = (targetHeight == standHeight) ? crouchHeight : standHeight;
                currentSpeed = (targetHeight == crouchHeight) ? crouchSpeed : walkSpeed;
            }
        
            void HandleMovement()
            {
                // Smooth height transition
                controller.height = Mathf.Lerp(controller.height, targetHeight, Time.deltaTime * StanceTransitionSpeed);
        
                if (isSliding)
                {
                    slideTimer -= Time.deltaTime;
                    if (slideTimer <= 0)
                    {
                        isSliding = false;
                        targetHeight = crouchHeight;
                    }
                    else
                    {
                        // Decelerate slide momentum over duration window
                        float slideFactor = (slideTimer / slideDuration);
                        float currentSlideVel = slideSpeed * slideFactor;
                        controller.Move(slideDirection * currentSlideVel * Time.deltaTime);
                    }
                }
                else
                {
                    float x = Input.GetAxis("Horizontal");
                    float z = Input.GetAxis("Vertical");
                    
                    bool isSprinting = Input.GetKey(KeyCode.LeftShift) && z > 0.1f;
                    currentSpeed = isSprinting ? sprintSpeed : (targetHeight == crouchHeight ? crouchSpeed : walkSpeed);
                    
                    moveVector = (transform.right * x + transform.forward * z).normalized;
                    controller.Move(moveVector * currentSpeed * Time.deltaTime);
                }
            }
        
            void ApplyGravity()
            {
                velocity.y += gravity * Time.deltaTime;
                controller.Move(velocity * Time.deltaTime);
            }
        }
    """.trimIndent()

    val SCRIPT_WEAPON_MANAGER = """
        using System.Collections;
        using UnityEngine;
        
        public class WeaponManager : MonoBehaviour
        {
            [Header("Combat Stats")]
            public float damage = 40f;
            public float range = 100f;
            public int maxAmmo = 30;
            private int currentAmmo;
            
            [Header("Aim Down Sights (ADS)")]
            public Camera mainCam;
            public Vector3 hipfirePosition;
            public Vector3 adsPosition;
            public float adsSpeed = 12f;
            public float hipFov = 60f;
            public float adsFov = 40f;
        
            [Header("CoD Recoil Forces")]
            public Transform weaponAnchor;
            public float recoilPitchPunch = 2f;
            public float recoilYawKick = 0.5f;
            public float recoilSnappiness = 8f;
            public float recoilReturnSpeed = 6f;
        
            private bool isAds;
            private bool isReloading;
            private Vector3 recoilPunch;
            private Vector3 targetRecoilRotation;
            private Vector3 currentRotation;
        
            void Start()
            {
                currentAmmo = maxAmmo;
            }
        
            void Update()
            {
                HandleAiming();
                HandleShooting();
                ApplyRecoilDecay();
            }
        
            void HandleAiming()
            {
                isAds = Input.GetMouseButton(1);
                
                // Smooth camera FOV zoom
                float targetFov = isAds ? adsFov : hipFov;
                mainCam.fieldOfView = Mathf.Lerp(mainCam.fieldOfView, targetFov, Time.deltaTime * adsSpeed);
        
                // Smooth gun align positions
                Vector3 targetPos = isAds ? adsPosition : hipfirePosition;
                transform.localPosition = Vector3.Lerp(transform.localPosition, targetPos, Time.deltaTime * adsSpeed);
            }
        
            void HandleShooting()
            {
                if (Input.GetMouseButtonDown(0) && currentAmmo > 0 && !isReloading)
                {
                    ShootHitscan();
                }
                else if (Input.GetMouseButtonDown(0) && currentAmmo <= 0)
                {
                    StartCoroutine(Reload());
                }
            }
        
            void ShootHitscan()
            {
                currentAmmo--;
                
                // Dynamic up-kick recoil punch
                targetRecoilRotation += new Vector3(-recoilPitchPunch, Random.Range(-recoilYawKick, recoilYawKick), 0);
        
                // Hitscan Ray projection
                RaycastHit hit;
                if (Physics.Raycast(mainCam.transform.position, mainCam.transform.forward, out hit, range))
                {
                    Debug.Log("Hit: " + hit.collider.name);
                    
                    // Trigger dynamic social hearts and views multipliers
                    SocialUIManager.Instance?.AddShares(100);
                    SocialUIManager.Instance?.SpawnHeartReaction();
                    
                    // Apply damage script interface
                    if (hit.collider.TryGetComponent<EnemyHP>(out var enemy))
                    {
                        enemy.TakeDamage(damage);
                    }
                }
            }
        
            IEnumerator Reload()
            {
                isReloading = true;
                yield return new WaitForSeconds(1.2f); // Core hand swap reload speed
                currentAmmo = maxAmmo;
                isReloading = false;
            }
        
            void ApplyRecoilDecay()
            {
                // Dynamic recoil spring decay
                targetRecoilRotation = Vector3.Lerp(targetRecoilRotation, Vector3.zero, recoilReturnSpeed * Time.deltaTime);
                currentRotation = Vector3.Slerp(currentRotation, targetRecoilRotation, recoilSnappiness * Time.fixedDeltaTime);
                weaponAnchor.localRotation = Quaternion.Euler(currentRotation);
            }
        }
    """.trimIndent()

    val SCRIPT_CAMERA_EFFECTS = """
        using UnityEngine;
        
        public class CameraEffects : MonoBehaviour
        {
            [Header("Procedural Head Sway (Bob)")]
            public float bobSpeed = 12f;
            public float bobAmount = 0.05f;
            private float bobTimer = 0f;
            private Vector3 defaultOffset;
        
            [Header("Weapon Motion Sway")]
            public float swayIntensity = 2f;
            public float swaySmoothMultiplier = 4f;
            
            [Header("DVR Glitch Stance and Hurt Effects")]
            public float damageGlitchTime = 0.2f;
            private float activeGlitchTimer;
            
            void Start()
            {
                defaultOffset = transform.localPosition;
            }
        
            void Update()
            {
                HandleHeadBobAndSway();
                HandleScreenGlitches();
            }
        
            void HandleHeadBobAndSway()
            {
                // Head Bobbing logic during moving
                float speed = Input.GetAxis("Horizontal") + Input.GetAxis("Vertical");
                if (Mathf.Abs(speed) > 0.1f)
                {
                    bobTimer += Time.deltaTime * bobSpeed;
                    float newY = defaultOffset.y + Mathf.Sin(bobTimer) * bobAmount;
                    transform.localPosition = new Vector3(transform.localPosition.x, newY, transform.localPosition.z);
                }
                else
                {
                    bobTimer = 0;
                    transform.localPosition = Vector3.Lerp(transform.localPosition, defaultOffset, Time.deltaTime * 5f);
                }
            }
            
            public void TriggerGlitchInterference()
            {
                activeGlitchTimer = damageGlitchTime;
            }
            
            void HandleScreenGlitches()
            {
                if (activeGlitchTimer > 0)
                {
                    activeGlitchTimer -= Time.deltaTime;
                    // Apply custom shader distortion / Chromatic Deviation parameters
                }
            }
        }
    """.trimIndent()

    val SCRIPT_SOCIAL_UI_MANAGER = """
        using UnityEngine;
        using UnityEngine;
        using UnityEngine.UI;
        using System.Collections;
        using TMPro;
        
        public class SocialUIManager : MonoBehaviour
        {
            public static SocialUIManager Instance;
        
            [Header("Dynamic Widgets")]
            public TextMeshProUGUI recTimerText;
            public TextMeshProUGUI sharesCountText;
            public TextMeshProUGUI activeViewText;
            public Transform heartsParent;
            public GameObject heartPrefab;
            
            private float streamTime;
            private int sharesScore;
            private int currentViewers = 180;
        
            void Awake()
            {
                Instance = this;
            }
        
            void Start()
            {
                StartCoroutine(LiveStreamSimulation());
            }
        
            void Update()
            {
                streamTime += Time.deltaTime;
                
                // Format timer like standard screen recording (e.g. 00:05:43)
                int hours = (int)(streamTime / 3600);
                int minutes = (int)((streamTime % 3600) / 60);
                int seconds = (int)(streamTime % 60);
                recTimerText.text = $"{hours:D2}:{minutes:D2}:{seconds:D2}";
            }
            
            public void AddShares(int val)
            {
                sharesScore += val;
                sharesCountText.text = $"{sharesScore:N0} SHARES";
            }
            
            public void SpawnHeartReaction()
            {
                GameObject h = Instantiate(heartPrefab, heartsParent);
                // Drift heart vertically on Canvas screen
                Destroy(h, 2.0f);
            }
        
            IEnumerator LiveStreamSimulation()
            {
                while (true)
                {
                    yield return new WaitForSeconds(Random.Range(2f, 4f));
                    currentViewers += Random.Range(-5, 10);
                    activeViewText.text = $"{currentViewers:N0} VIEWER STREAM";
                }
            }
        }
    """.trimIndent()
}
