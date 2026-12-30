# Stay-home schedule option follows the pet home timezone

**Source:** PR #222 (branch `stay-home-schedule-control`, stay-home schedule control, 2026-12-29). Pins the third scheduling option and its helper states on device.

## Steps

1. Run `bash scripts/manual_qa_boot.sh fresh`.
2. Open the Pets tab and add a pet with Name and Home timezone `America/New_York`.
3. Open the pet, tap Add medication, fill Name and Dose amount, choose a dose unit, and open the Schedule section.
4. Look at the anchor options above Time-sensitive.
5. Select `Pet's home timezone` and tap Save medication.
6. Return to the Pets tab, open the Med List tab, expand the medication's group, tap the schedule row, tap Edit, and check Scheduling mode.
7. Create a second pet with Home timezone blank, open Add medication for it, and open the Schedule section.

## Expected result

Step 4 shows `Pet's home timezone` between Normal scheduling and Time-sensitive with helper `Dose times follow America/New_York even when your phone changes timezone`. Step 5 saves. Step 6 shows `Pet's home timezone` selected with the same helper. Step 7 shows the option disabled with helper `Add a home timezone on the pet's edit screen first`.
