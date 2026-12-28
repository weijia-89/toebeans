# Add Pet keeps the typed home timezone

**Source:** PR for branch `pet-create-zone` (2026-12-27 sprint). Pins the create-path fix for `Pet.homeTimezone` persistence on the device.

## Steps

1. Open the Pets tab and tap Add pet.
2. Fill Name (required).
3. Type `America/New_York` in the Home timezone field.
4. Tap Save.
5. Reopen the pet's edit screen.

## Expected result

The Home timezone field shows `America/New_York` after save and reopen. Repeating with the field left blank saves a pet with no home zone. Typing an invalid zone such as `Mars/Olympus_Mons` keeps Save disabled with the existing inline error.
