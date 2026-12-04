package com.bornfire.brrs.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Validates one CRB data row against the "Business Rules" / "Validations Rules"
 * columns of the Proposed Layout sheet (BOB Form G input layout).
 *
 * ERROR   = blocks the upload (nothing is saved).
 * WARNING = logged only, the record is still accepted (rules that say "flag the record" / "default to ...").
 *
 * Month End Date (MED) = the report date selected on the CRB screen.
 */
public class CRBUploadValidator {

	private static final Logger logger = LoggerFactory.getLogger(CRBUploadValidator.class);

	/** How many errors are shown to the user in the pop-up (all are written to the log). */
	private static final int MAX_SHOWN = 15;

	// ------------------------------------------------------------------
	// Issue holder
	// ------------------------------------------------------------------
	public static class Issue {
		public final int row;
		public final String column;
		public final String message;
		public final boolean error;

		Issue(int row, String column, String message, boolean error) {
			this.row = row;
			this.column = column;
			this.message = message;
			this.error = error;
		}

		@Override
		public String toString() {
			return "Row " + row + " | " + column + " : " + message;
		}
	}

	// ------------------------------------------------------------------
	// Field spec  (column : Alpha/Numeric : max length)  - from the "Format" / "Field length" columns
	// ------------------------------------------------------------------
	private static final String[] SPEC = { "DATA_RECORD:A:1", "OMANG_ID:N:13", "PASSPORT_NUMBER:A:16", "GENDER:A:1",
			"DATE_OF_BIRTH:N:8", "BRANCH_CODE:A:8", "ACCOUNT_NUMBER:A:25", "SUB_ACCOUNT_NUMBER:A:4", "SURNAME:A:25",
			"TITLE:A:5", "FORENAME_OR_INITIAL_1:A:14", "FORENAME_OR_INITIAL_2:A:14", "FORENAME_OR_INITIAL_3:A:14",
			"RESIDENTIAL_ADDRESS_LINE_1:A:25", "RESIDENTIAL_ADDRESS_LINE_2:A:25", "RESIDENTIAL_ADDRESS_LINE_3:A:25",
			"RESIDENTIAL_ADDRESS_LINE_4:A:25", "POSTAL_CODE_RESIDENTIAL:A:6", "OWNER_TENANT:A:1",
			"POSTAL_ADDRESS_LINE_1:A:25", "POSTAL_ADDRESS_LINE_2:A:25", "POSTAL_ADDRESS_LINE_3:A:25",
			"POSTAL_ADDRESS_LINE_4:A:25", "POST_CODE_POSTAL:A:6", "OWNERSHIP_TYPE:A:2", "REASON:A:2",
			"PAYMENT_TYPE:A:2", "TYPE_OF_ACCOUNT:A:2", "DATE_ACCOUNT_OPENED:N:8", "DEFERRED_PAYMENT_START_DATE:N:8",
			"LAST_PAYMENT_RECEIVED_DATE:N:8", "OPENING_BALANCE_CREDIT_LIMIT:N:9", "CURRENT_BALANCE:N:9",
			"CURRENT_BALANCE_DEBIT_IND:A:1", "AMOUNT_OVERDUE:N:9", "INSTALMENT_AMOUNT:N:9", "MONTHS_IN_ARREARS:N:2",
			"STATUS_CODE:A:2", "REPAYMENT_FREQUENCY:N:2", "TERMS:N:4", "STATUS_DATE:N:8",
			"OLD_SUPPLIER_BRANCH_CODE:A:8", "OLD_ACCOUNT_NUMBER:A:25", "OLD_SUB_ACCOUNT_NO:A:4",
			"OLD_SUPPLIER_REFERENCE_NO:A:10", "H_TELEPHONE:A:16", "CELLULAR_TELEPHONE:A:16", "W_TELEPHONE:A:16",
			"EMPLOYER_DETAIL:A:60", "INCOME:N:9", "INCOME_FREQUENCY:A:1", "OCCUPATION:A:20", "THIRD_PARTY_NAME:A:60",
			"ACCOUNT_SOLD_TO_THIRD_PARTY:N:2", "NO_OF_PARTICIPANTS_JOINT:N:3", "FILLER:A:2" };

	private static final Map<String, Integer> MAX_LEN = new LinkedHashMap<String, Integer>();
	private static final Set<String> NUMERIC = new HashSet<String>();

	static {
		for (String s : SPEC) {
			String[] p = s.split(":");
			MAX_LEN.put(p[0], Integer.valueOf(p[2]));
			if ("N".equals(p[1])) {
				NUMERIC.add(p[0]);
			}
		}
	}

	// ------------------------------------------------------------------
	// Code tables (from the lookup sheets of the workbook)  - edit here if a table changes
	// ------------------------------------------------------------------
	private static final Set<String> OWNERSHIP_TYPES = set("00", "01", "02", "03", "04", "05");
	private static final Set<String> PAYMENT_TYPES = set("00", "01", "02", "03", "04", "05", "06", "07", "08", "09",
			"10");
	private static final Set<String> REPAYMENT_FREQ = set("00", "01", "02", "03", "04", "05", "06");
	private static final Set<String> INCOME_FREQ = set("M", "W", "F", "Q", "A");
	private static final Set<String> ACCOUNT_TYPES = set("B", "C", "D", "E", "F", "G", "H", "I", "M", "N", "O", "P",
			"R", "S", "T", "V", "Y");
	private static final Set<String> STATUS_CODES = set("A", "B", "C", "D", "E", "I", "J", "L", "N", "O", "P", "T",
			"U", "V", "W", "X", "Y", "Z");
	private static final Set<String> TITLES = set("ADV", "CAPT", "COL", "DR", "DS", "JUDGE", "KAPT", "KOL", "LADY",
			"LORD", "LT", "MAJ", "ME", "MEJ", "MEV", "MISS", "MNR", "MR", "MRS", "MS", "PAST", "PROF", "REV", "SERS",
			"SGT", "SIR");

	/** Account types that are loans with a fixed term / instalment (rules on Opening Balance, Instalment, Terms). */
	private static final Set<String> LOAN_TYPES = set("B", "D", "H", "I", "M", "N", "P", "T", "Y");

	/** Status codes that may only be used with certain account types (Status Code rules). */
	private static final Map<String, Set<String>> STATUS_ALLOWED_TYPES = new HashMap<String, Set<String>>();

	static {
		STATUS_ALLOWED_TYPES.put("P", set("B", "C", "E", "F", "G", "H", "O", "R", "U", "V", "W", "Z"));
		STATUS_ALLOWED_TYPES.put("I", set("B", "C", "E", "G", "O", "R", "V", "Z"));
		STATUS_ALLOWED_TYPES.put("J", set("B", "E", "H", "I", "N", "Y"));
		STATUS_ALLOWED_TYPES.put("T", set("B", "D", "E", "H", "I", "M", "N", "T", "Y"));
	}

	// ------------------------------------------------------------------
	// State
	// ------------------------------------------------------------------
	private final LocalDate med; // Month End Date = report date
	private final LocalDate today = LocalDate.now();
	private final List<Issue> issues = new ArrayList<Issue>();

	private int row;
	private Map<String, String> v;

	public CRBUploadValidator(java.util.Date reportDate) {
		this.med = new java.sql.Date(reportDate.getTime()).toLocalDate();
	}

	public List<Issue> getIssues() {
		return issues;
	}

	public int errorCount() {
		int n = 0;
		for (Issue i : issues) {
			if (i.error) {
				n++;
			}
		}
		return n;
	}

	public int warningCount() {
		return issues.size() - errorCount();
	}

	/** Throws IllegalArgumentException (shown in the upload pop-up) when any ERROR was found. */
	public void throwIfErrors() {
		int errors = errorCount();
		for (Issue i : issues) {
			if (i.error) {
				logger.error("CRB upload validation - {}", i);
			} else {
				logger.warn("CRB upload validation - {}", i);
			}
		}
		if (errors == 0) {
			if (warningCount() > 0) {
				logger.warn("CRB upload: {} warning(s), upload continues.", warningCount());
			}
			return;
		}
		StringBuilder sb = new StringBuilder();
		sb.append("Upload rejected - ").append(errors).append(" validation error(s) found. Nothing was saved.");
		int shown = 0;
		for (Issue i : issues) {
			if (!i.error) {
				continue;
			}
			if (shown == MAX_SHOWN) {
				sb.append("\n... and ").append(errors - MAX_SHOWN).append(" more (see the server log).");
				break;
			}
			sb.append("\n").append(i);
			shown++;
		}
		throw new IllegalArgumentException(sb.toString());
	}

	// ------------------------------------------------------------------
	// Entry point: call once per data row. 'values' = column name -> raw cell text.
	// ------------------------------------------------------------------
	public void validateRow(int excelRow, Map<String, String> values) {
		this.row = excelRow;
		this.v = values;

		checkFormats();
		identity();
		names();
		addresses();
		account();
		dates();
		amounts();
		status();
		contact();
		income();
		thirdPartyAndJoint();
	}

	// ==================================================================
	// 1. Generic format rules: max length + numeric-only (Format / Field length columns)
	// ==================================================================
	private void checkFormats() {
		for (Map.Entry<String, Integer> e : MAX_LEN.entrySet()) {
			String col = e.getKey();
			if ("FILLER".equals(col)) {
				continue;
			}
			String s = val(col);
			if (s.isEmpty()) {
				continue;
			}
			if (s.length() > e.getValue()) {
				err(col, "length " + s.length() + " is more than the allowed " + e.getValue() + ".");
			}
			if (NUMERIC.contains(col) && !s.matches("\\d+")) {
				err(col, "must be numeric - digits only, whole Pula, no decimals or signs (found '" + s + "').");
			}
		}
	}

	// ==================================================================
	// 2. Matching information: Data record, OMANG, Passport, Gender, DOB
	// ==================================================================
	private void identity() {
		if (!"D".equalsIgnoreCase(val("DATA_RECORD"))) {
			err("DATA_RECORD", "Data record must be D for monthly update.");
		}

		String omang = val("OMANG_ID");
		String passport = val("PASSPORT_NUMBER");
		if (omang.isEmpty() && passport.isEmpty()) {
			err("OMANG_ID", "mandatory unless a Passport / Other ID number is supplied.");
		}
		if (!omang.isEmpty() && omang.matches("\\d+")) {
			boolean ok = omang.length() == 9 && (omang.charAt(4) == '1' || omang.charAt(4) == '2')
					&& !in(omang, "000000000", "111111111", "222222222", "333333333");
			if (!ok) {
				err("OMANG_ID", "invalid Botswana ID - must be 9 digits, 5th digit 1 or 2, and not 000000000 / 111111111 / 222222222 / 333333333 (found '"
						+ omang + "').");
			}
		}
		// Passport: all countries are allowed (no BN+7 check) - see the training-session comment in the layout.

		String gender = up("GENDER");
		if (gender.isEmpty()) {
			warn("GENDER", "not supplied (M or F expected).");
		} else if (!in(gender, "M", "F")) {
			err("GENDER", "must be M (Male) or F (Female), found '" + gender + "'.");
		}

		String dobText = val("DATE_OF_BIRTH");
		if (dobText.isEmpty()) {
			err("DATE_OF_BIRTH", "mandatory.");
		} else {
			LocalDate dob = d8(dobText);
			if (dob == null) {
				err("DATE_OF_BIRTH", "must be a valid date in CCYYMMDD format (found '" + dobText + "').");
			} else if (dob.isAfter(today)) {
				err("DATE_OF_BIRTH", "cannot be in the future.");
			}
		}
	}

	// ==================================================================
	// 3. Names
	// ==================================================================
	private void names() {
		String surname = up("SURNAME");
		if (surname.isEmpty()) {
			err("SURNAME", "mandatory field not populated.");
		} else {
			if (surname.length() <= 2) {
				err("SURNAME", "must be more than 2 characters.");
			}
			if (!surname.matches(".*[AEIOUY].*")) {
				err("SURNAME", "must contain at least one vowel (A, E, I, O, U or Y).");
			}
			if (!surname.matches("[A-Z' -]+")) {
				err("SURNAME", "contains invalid characters. Allowed: A-Z, hyphen, apostrophe, space.");
			}
		}

		String title = up("TITLE");
		if (!title.isEmpty() && !TITLES.contains(title)) {
			warn("TITLE", "'" + title + "' is not in the Title table.");
		}

		boolean anyForename = false;
		for (String col : new String[] { "FORENAME_OR_INITIAL_1", "FORENAME_OR_INITIAL_2", "FORENAME_OR_INITIAL_3" }) {
			String s = up(col);
			if (s.isEmpty()) {
				continue;
			}
			if (s.matches("[A-Z' -]+")) {
				anyForename = true;
			} else {
				err(col, "contains invalid characters. Allowed: A-Z, hyphen, apostrophe, space.");
			}
		}
		if (!anyForename) {
			err("FORENAME_OR_INITIAL_1", "no valid forename provided (Forename 1, 2 and 3 are all blank or invalid).");
		}
	}

	// ==================================================================
	// 4. Addresses
	// ==================================================================
	private void addresses() {
		if (val("RESIDENTIAL_ADDRESS_LINE_1").isEmpty()) {
			err("RESIDENTIAL_ADDRESS_LINE_1", "mandatory (street / building number and name).");
		}
		if (val("RESIDENTIAL_ADDRESS_LINE_2").isEmpty()) {
			err("RESIDENTIAL_ADDRESS_LINE_2", "mandatory (suburb).");
		}
		String ot = up("OWNER_TENANT");
		if (!ot.isEmpty() && !in(ot, "O", "T")) {
			err("OWNER_TENANT", "may only be O or T (or blank), found '" + ot + "'.");
		}
	}

	// ==================================================================
	// 5. Account information
	// ==================================================================
	private void account() {
		if (val("ACCOUNT_NUMBER").isEmpty()) {
			err("ACCOUNT_NUMBER", "Account Number is mandatory.");
		}
		// Sheet says Mandatory. Change err -> warn here if CBS delivers it blank.
		if (val("SUB_ACCOUNT_NUMBER").isEmpty()) {
			err("SUB_ACCOUNT_NUMBER", "mandatory (part of the unique match key).");
		}

		String own = code2("OWNERSHIP_TYPE");
		if (own.isEmpty()) {
			err("OWNERSHIP_TYPE", "Ownership Type is mandatory.");
		} else if (!OWNERSHIP_TYPES.contains(own)) {
			err("OWNERSHIP_TYPE", "'" + own + "' is not in the Ownership Type table (00-05).");
		}

		if (val("REASON").isEmpty()) {
			warn("REASON", "Loan Reason not supplied - defaults to 00.");
		}

		String pay = code2("PAYMENT_TYPE");
		if (pay.isEmpty()) {
			warn("PAYMENT_TYPE", "not supplied - defaults to 00.");
		} else if (!PAYMENT_TYPES.contains(pay)) {
			err("PAYMENT_TYPE", "'" + pay + "' is not in the Payment Type table (00-10).");
		}

		String type = up("TYPE_OF_ACCOUNT");
		if (type.isEmpty()) {
			err("TYPE_OF_ACCOUNT", "Type of Account is mandatory.");
		} else if (!ACCOUNT_TYPES.contains(type)) {
			err("TYPE_OF_ACCOUNT", "'" + type + "' is not in the Account Types table.");
		}
	}

	// ==================================================================
	// 6. Dates: Account opened, Deferred payment, Last payment
	// ==================================================================
	private void dates() {
		String status = up("STATUS_CODE");

		// ---- Date Account Opened ----
		String openText = val("DATE_ACCOUNT_OPENED");
		if (openText.isEmpty()) {
			err("DATE_ACCOUNT_OPENED", "mandatory field not populated.");
		} else {
			LocalDate opened = d8(openText);
			if (opened == null) {
				err("DATE_ACCOUNT_OPENED", "must be a valid date in CCYYMMDD format (found '" + openText + "').");
			} else {
				if (opened.isAfter(today)) {
					err("DATE_ACCOUNT_OPENED", "date supplied is a future date.");
				}
				if (opened.isAfter(med.plusDays(31))) {
					err("DATE_ACCOUNT_OPENED", "must be before Month End Date - date is more than 31 days after it.");
				}
				if (opened.isAfter(med) && in(status, "I", "L", "J", "W")) {
					err("DATE_ACCOUNT_OPENED", "is after Month End Date and Status Code is " + status + " - rejected.");
				}
			}
		}

		// ---- Deferred Payment Start Date ----
		String dpText = val("DEFERRED_PAYMENT_START_DATE");
		boolean dpGiven = !dpText.isEmpty() && !dpText.matches("0+");
		boolean paymentType02 = "02".equals(code2("PAYMENT_TYPE"));
		if (paymentType02 && !dpGiven) {
			err("DEFERRED_PAYMENT_START_DATE", "mandatory when Payment Type = 02.");
		}
		if (dpGiven) {
			LocalDate dp = d8(dpText);
			if (dp == null) {
				err("DEFERRED_PAYMENT_START_DATE", "must be a valid date in CCYYMMDD format (found '" + dpText + "').");
			} else if (paymentType02) {
				if (!dp.isAfter(med)) {
					err("DEFERRED_PAYMENT_START_DATE", "must be after Month End Date for Payment Type 02.");
				}
				if (dp.isAfter(med.plusMonths(24))) {
					err("DEFERRED_PAYMENT_START_DATE", "may not be 24+ months after Month End Date for Payment Type 02.");
				}
			}
		}

		// ---- Date on which Last Payment was Received ----
		String lpText = val("LAST_PAYMENT_RECEIVED_DATE");
		if (!lpText.isEmpty() && !lpText.matches("0+")) {
			LocalDate lp = d8(lpText);
			if (lp == null) {
				err("LAST_PAYMENT_RECEIVED_DATE", "must be a valid date in CCYYMMDD format (found '" + lpText + "').");
			} else {
				if (lp.isAfter(today)) {
					err("LAST_PAYMENT_RECEIVED_DATE", "date supplied is a future date.");
				}
				if (lp.isAfter(med.plusDays(31))) {
					err("LAST_PAYMENT_RECEIVED_DATE", "must be before Month End Date - date is more than 31 days after it.");
				}
				if (in(status, "W", "I", "J", "L") && !lp.isBefore(med)) {
					err("LAST_PAYMENT_RECEIVED_DATE", "must be before Month End Date for Status Code " + status + ".");
				}
				if (lp.isBefore(med.minusMonths(60))) {
					warn("LAST_PAYMENT_RECEIVED_DATE", "is more than 60 months before Month End Date (prescription period).");
				}
			}
		}
	}

	// ==================================================================
	// 7. Amounts: Opening balance, Current balance, Overdue, Instalment, Months in arrears, Terms, Repayment freq
	// ==================================================================
	private void amounts() {
		String type = up("TYPE_OF_ACCOUNT");
		String status = up("STATUS_CODE");
		String statusTxt = status.isEmpty() ? "NULL" : status;
		boolean loanType = LOAN_TYPES.contains(type);

		BigDecimal open = num("OPENING_BALANCE_CREDIT_LIMIT");
		BigDecimal cur = num("CURRENT_BALANCE");
		BigDecimal overdue = num("AMOUNT_OVERDUE");
		BigDecimal inst = num("INSTALMENT_AMOUNT");
		BigDecimal mia = num("MONTHS_IN_ARREARS");
		BigDecimal terms = num("TERMS");

		// ---- Opening Balance / Credit Limit ----
		if (val("OPENING_BALANCE_CREDIT_LIMIT").isEmpty()) {
			err("OPENING_BALANCE_CREDIT_LIMIT", "mandatory.");
		} else if (open != null) {
			if (loanType && (status.isEmpty() || in(status, "A", "D", "E", "I", "J", "K", "L", "U", "W", "Y", "Z"))
					&& open.signum() <= 0) {
				err("OPENING_BALANCE_CREDIT_LIMIT",
						"must be > 0 for Account Type " + type + " and Status Code " + statusTxt + ".");
			}
			if (in(type, "F", "O", "S", "U", "W", "X") && open.signum() != 0) {
				err("OPENING_BALANCE_CREDIT_LIMIT", "must be 0 for Account Type " + type + ".");
			}
		}

		// ---- Current Balance + Debit Indicator ----
		String ind = up("CURRENT_BALANCE_DEBIT_IND");
		if (ind.isEmpty()) {
			err("CURRENT_BALANCE_DEBIT_IND", "mandatory (D or C).");
		} else if (!in(ind, "D", "C")) {
			err("CURRENT_BALANCE_DEBIT_IND", "must be D or C, found '" + ind + "'.");
		}
		if (cur != null && in(status, "E", "I", "J", "L", "W", "Y") && cur.signum() <= 0) {
			err("CURRENT_BALANCE", "must be > 0 for Status Code " + status + ".");
		}
		if ("C".equals(ind)) {
			if (overdue != null && overdue.signum() != 0) {
				err("AMOUNT_OVERDUE", "must be 0 when Current Balance Indicator = C.");
			}
			if (mia != null && mia.signum() != 0) {
				err("MONTHS_IN_ARREARS", "must be 0 when Current Balance Indicator = C.");
			}
		}

		// ---- Amount Overdue ----
		if (overdue != null && in(status, "C", "P", "T", "V") && overdue.signum() != 0) {
			err("AMOUNT_OVERDUE", "must be 0 for Status Code " + status + ".");
		}
		if (mia != null && mia.signum() > 0 && (overdue == null || overdue.signum() <= 0)
				&& !in(status, "B", "C", "G", "H", "K", "M", "P", "S", "T", "U", "X", "Z")) {
			err("AMOUNT_OVERDUE", "must be > 0 when Months in Arrears > 0.");
		}
		if (in(status, "I", "L", "J", "W")) {
			if (overdue == null || overdue.signum() <= 0) {
				err("AMOUNT_OVERDUE", "must be > 0 for Status Code " + status + ".");
			}
			if (mia == null || mia.signum() <= 0) {
				err("MONTHS_IN_ARREARS", "must be > 0 for Status Code " + status + ".");
			}
		}

		// ---- Instalment Amount ----
		if (loanType && status.isEmpty() && (inst == null || inst.signum() <= 0)) {
			err("INSTALMENT_AMOUNT", "must be > 0 for Account Type " + type + " and Status Code NULL.");
		}
		if (in(status, "E", "I", "J", "L", "W", "Y") && (inst == null || inst.signum() <= 0)) {
			err("INSTALMENT_AMOUNT", "must be > 0 for Status Code " + status + ".");
		}

		// ---- Loan Term ----
		if (in(type, "D", "H", "I", "N", "P", "T", "Y") && (terms == null || terms.signum() <= 0)) {
			err("TERMS", "must be > 0 for Account Type " + type + ".");
		}

		// ---- Repayment Frequency ----
		String rf = code2("REPAYMENT_FREQUENCY");
		if (rf.isEmpty()) {
			err("REPAYMENT_FREQUENCY", "mandatory.");
		} else if (!REPAYMENT_FREQ.contains(rf)) {
			err("REPAYMENT_FREQUENCY", "'" + rf + "' is not in the Repayment Frequency table (00-06).");
		}
	}

	// ==================================================================
	// 8. Status code + Status date
	// ==================================================================
	private void status() {
		String status = up("STATUS_CODE");
		String type = up("TYPE_OF_ACCOUNT");

		if (!status.isEmpty()) {
			if (!STATUS_CODES.contains(status)) {
				err("STATUS_CODE", "'" + status + "' is not a valid Status Code.");
			} else {
				Set<String> allowed = STATUS_ALLOWED_TYPES.get(status);
				if (allowed != null && !type.isEmpty() && !allowed.contains(type)) {
					err("STATUS_CODE", "Status Code " + status + " is not allowed for Account Type " + type + ".");
				}
				if ("L".equals(status) && in(type, "S", "L")) {
					err("STATUS_CODE", "Status Code L is not allowed for Account Type " + type + ".");
				}
				if ("V".equals(type) && !in(status, "B", "C", "D", "I", "L", "W", "Y", "U", "P", "Z")) {
					err("STATUS_CODE", "Status Code " + status + " is not allowed for Account Type V.");
				}
			}
		}

		String sdText = val("STATUS_DATE");
		boolean sdGiven = !sdText.isEmpty() && !sdText.matches("0+");
		if (!status.isEmpty() && !in(status, "B", "C", "D", "P", "S", "T", "U", "V", "Y", "Z") && !sdGiven) {
			err("STATUS_DATE", "mandatory for Status Code " + status + ".");
		}
		if (sdGiven) {
			LocalDate sd = d8(sdText);
			if (sd == null) {
				err("STATUS_DATE", "must be a valid date in CCYYMMDD format (found '" + sdText + "').");
			} else {
				if (sd.isAfter(med.plusDays(31)) && !"Y".equals(status)) {
					err("STATUS_DATE", "must be before Month End Date - date is more than 31 days after it.");
				}
				if (in(status, "W", "I", "J", "L") && sd.isBefore(med.minusMonths(12))) {
					err("STATUS_DATE", "cannot be more than 12 months before Month End Date for Status Code " + status + ".");
				}
			}
		}
	}

	// ==================================================================
	// 9. Contact details (rules say "flag the record" -> WARNING)
	// ==================================================================
	private void contact() {
		for (String col : new String[] { "H_TELEPHONE", "CELLULAR_TELEPHONE", "W_TELEPHONE" }) {
			String s = val(col);
			if (s.isEmpty()) {
				continue;
			}
			if (!s.matches("\\d+")) {
				warn(col, "phone number is not numeric.");
			} else if (s.length() != 10) {
				warn(col, "phone number should have exactly 10 digits (has " + s.length() + ").");
			}
		}
	}

	// ==================================================================
	// 10. Income / Occupation
	// ==================================================================
	private void income() {
		BigDecimal income = num("INCOME");
		String freq = up("INCOME_FREQUENCY");
		if (income != null && income.signum() > 0 && freq.isEmpty()) {
			err("INCOME_FREQUENCY", "mandatory when Income is populated.");
		}
		if (!freq.isEmpty() && !INCOME_FREQ.contains(freq)) {
			err("INCOME_FREQUENCY", "'" + freq + "' is not valid (M, W, F, Q or A).");
		}
		String occ = up("OCCUPATION");
		if (!occ.isEmpty() && !occ.matches("[A-Z0-9' -]+")) {
			err("OCCUPATION", "only A-Z, 0-9, apostrophe, hyphen and space are allowed.");
		}
	}

	// ==================================================================
	// 11. Third party / Joint loan
	// ==================================================================
	private void thirdPartyAndJoint() {
		String sold = code2("ACCOUNT_SOLD_TO_THIRD_PARTY");
		if (!sold.isEmpty() && !in(sold, "00", "01")) {
			err("ACCOUNT_SOLD_TO_THIRD_PARTY", "must be 00 or 01, found '" + sold + "'.");
		}
		if ("01".equals(sold) && val("THIRD_PARTY_NAME").isEmpty()) {
			err("THIRD_PARTY_NAME", "mandatory when Account Sold to Third Party = 01.");
		}

		if ("02".equals(code2("OWNERSHIP_TYPE"))) {
			BigDecimal n = num("NO_OF_PARTICIPANTS_JOINT");
			if (n == null || n.signum() <= 0) {
				err("NO_OF_PARTICIPANTS_JOINT", "must be > 0 when Ownership Type = 02 (Joint Loan).");
			}
		}
	}

	// ==================================================================
	// Helpers
	// ==================================================================
	private String val(String col) {
		String s = v.get(col);
		return s == null ? "" : s.trim();
	}

	private String up(String col) {
		return val(col).toUpperCase();
	}

	/** 2-character code: Excel may turn "02" into the number 2, so a single digit is left-padded with 0. */
	private String code2(String col) {
		String s = up(col);
		return s.matches("\\d") ? "0" + s : s;
	}

	private BigDecimal num(String col) {
		String s = val(col);
		if (s.isEmpty()) {
			return null;
		}
		try {
			return new BigDecimal(s);
		} catch (NumberFormatException e) {
			return null; // already reported by checkFormats()
		}
	}

	/** Parses CCYYMMDD strictly (rejects 20260231 etc.). Returns null when invalid. */
	private static LocalDate d8(String s) {
		if (s == null || !s.matches("\\d{8}")) {
			return null;
		}
		try {
			return LocalDate.parse(s, DateTimeFormatter.BASIC_ISO_DATE);
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	private static boolean in(String value, String... options) {
		return Arrays.asList(options).contains(value);
	}

	private static Set<String> set(String... items) {
		return new HashSet<String>(Arrays.asList(items));
	}

	private void err(String col, String msg) {
		issues.add(new Issue(row, col, msg, true));
	}

	private void warn(String col, String msg) {
		issues.add(new Issue(row, col, msg, false));
	}
}
