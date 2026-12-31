//CHECKSTYLE:OFF
/**
 * Copyright (c) 2001-2002. Department of Family Medicine, McMaster University. All Rights Reserved.
 * This software is published under the GPL GNU General Public License.
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 * <p>
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * <p>
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA 02111-1307, USA.
 * <p>
 * This software was written for the
 * Department of Family Medicine
 * McMaster University
 * Hamilton
 * Ontario, Canada
 */


package ca.openosp.openo.eform.data;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.FormElement;
import ca.openosp.openo.documentManager.ConvertToEdoc;
import ca.openosp.openo.utility.MiscUtils;
import ca.openosp.openo.util.StringBuilderUtils;
import ca.openosp.openo.util.UtilDateUtilities;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class EFormBase {
    protected final String imageMarker = "${oscar_image_path}";
    protected final String jsMarker = "${oscar_javascript_path}";
    protected final String signatureMarker = "${oscar_signature_code}";
    protected final String sourceMarker = "${source}";
    protected final String fdidMarker = "${fdid}";

    protected String fdid;
    protected String fid;
    protected String formName;
    protected String formSubject;
    protected String formHtml;
    protected String formFileName;
    protected String formCreator;
    protected String demographicNo;
    protected String providerNo;
    protected String formDate;
    protected String formTime;
    protected boolean showLatestFormOnly = false;
    protected boolean patientIndependent = false;
    protected String roleType;
    private Document document;
    private String realPath;

    protected ArrayList<String> updateFields = new ArrayList<String>();

    public EFormBase() {

    }

    public EFormBase(String fid, String formName, String formSubject,
                     String formFileName, String formHtml, String roleType) {
        this.fid = fid;
        this.formName = formName;
        this.formSubject = formSubject;
        this.formHtml = formHtml;
        this.formFileName = formFileName;
        this.roleType = roleType;
        dateTimeStamp();
    }

    public EFormBase(String fid, String formName, String formSubject,
                     String formFileName, String formHtml, boolean showLatestFormOnly, boolean patientIndependent, String roleType) {
        this.fid = fid;
        this.formName = formName;
        this.formSubject = formSubject;
        this.formHtml = formHtml;
        this.formFileName = formFileName;
        this.showLatestFormOnly = showLatestFormOnly;
        this.patientIndependent = patientIndependent;
        this.roleType = roleType;
        dateTimeStamp();
    }

    public void setImagePath() {
        String output = "/oscar/eform/displayImage.do?imagefile=";
        StringBuilder html = new StringBuilder(formHtml);
        int pointer = StringBuilderUtils.indexOfIgnoreCase(html, imageMarker, 0);
        while (pointer >= 0) {
            html = html.replace(pointer, pointer + imageMarker.length(), output);
            pointer = StringBuilderUtils.indexOfIgnoreCase(html, imageMarker, 0);
        }
        formHtml = html.toString();
    }

    //------------getters/setters----
    public String getFormTime() {
        return formTime;
    }

    public void setFormTime(String formTime) {
        this.formTime = formTime;
    }

    public String getFormDate() {
        return formDate;
    }

    public void setFormDate(String formDate) {
        this.formDate = formDate;
    }

    public java.lang.String getFid() {
        return fid;
    }

    public void setFid(String fid) {
        this.fid = fid;
    }

    public String getFormName() {
        return formName;
    }

    public void setFormName(String formName) {
        this.formName = formName;
    }

    public String getRoleType() {
        return roleType;
    }

    public void setRoleType(String roleType) {
        this.roleType = roleType;
    }

    public String getFormHtml() {
        if (this.document != null) {
            /*
             * This ensures that HTML edited in a DOM object
             * is fetched as a required String object.
             */
            this.formHtml = document.outerHtml();
            this.document = null;
        }
        return formHtml;
    }

    public void setFormHtml(String formHtml) {
        this.formHtml = formHtml;
    }

    public String getDemographicNo() {
        return demographicNo;
    }

    public void setDemographicNo(String demographicNo) {
        this.demographicNo = demographicNo;
    }

    public String getFormSubject() {
        if (formSubject == null) {
            return "";
        }
        return formSubject;
    }

    public void setFormSubject(String formSubject) {
        this.formSubject = formSubject;
    }

    public String getProviderNo() {
        return providerNo;
    }

    public void setProviderNo(String providerNo) {
        this.providerNo = providerNo;
    }

    public void setFormFileName(String formFileName) {
        this.formFileName = formFileName;
    }

    public String getFormFileName() {
        return formFileName;
    }

    private void dateTimeStamp() {
        formDate = UtilDateUtilities.DateToString(new Date(), "yyyy-MM-dd");
        formTime = UtilDateUtilities.DateToString(new Date(), "HH:mm:ss");
    }

    public void setFormCreator(String formCreator) {
        this.formCreator = formCreator;
    }

    public String getFormCreator() {
        return this.formCreator;
    }

    public boolean isShowLatestFormOnly() {
        return this.showLatestFormOnly;
    }

    public void setShowLatestFormOnly(boolean showLatestFormOnly) {
        this.showLatestFormOnly = showLatestFormOnly;
    }

    public boolean isPatientIndependent() {
        return this.patientIndependent;
    }

    public void setPatientIndependent(boolean patientIndependent) {
        this.patientIndependent = patientIndependent;
    }

    /*
     * Parse and fetch the JSoup DOM for clean HTML and accurate editing.
     * TODO this method should be used in all of the extended classes in place of the String.replace methods
     */
    protected Document getDocument() {
        if (this.document == null && this.formHtml != null) {
            /*
             * use the ConvertToEdoc utilities for consistent use of the JSoup parser.
             */
            this.document = ConvertToEdoc.getDocument(this.formHtml, this.realPath);
            // Fields left outside their form in the parsed HTML are not saved, so move the form.
            if (this.document != null && hasFieldsOutsideForms(this.document)) {
                String fixedHtml = moveFormsAroundFields(this.formHtml);
                if (fixedHtml != null) {
                    this.document = ConvertToEdoc.getDocument(fixedHtml, this.realPath);
                } else {
                    MiscUtils.getLogger().warn("eForm " + this.fid + " has fields outside its form that could not be put back inside it");
                }
            }
        }
        if (this.document == null) {
            MiscUtils.getLogger().error("There was a problem while parsing this eForm into a JSoup DOM. Exception needed?");
        }
        return document;
    }

    /**
     * Checks whether any form in the parsed HTML has fields outside it.
     *
     * <p>For example, in this eForm HTML the form is closed after its div has ended:</p>
     * <pre>{@code
     * <div><form><input name="a"></div>
     * <div><input name="b"></div></form>
     * }</pre>
     * <p>jsoup ends the form at the first {@code </div>}, so in the parsed HTML field b is
     * outside the form and the browser does not send it on submit.</p>
     *
     * @param document Document the parsed eForm HTML
     * @return boolean true when a form has a field outside it
     * @since 2026-12-30
     */
    static boolean hasFieldsOutsideForms(Document document) {
        for (FormElement form : document.select("form").forms()) {
            if (!fieldsOutside(form).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Moves each form tag so the form holds all of its fields.
     *
     * <p>For the example in {@link #hasFieldsOutsideForms(Document)}, the result is:</p>
     * <pre>{@code
     * <form><div><input name="a"></div>
     * <div><input name="b"></div></form>
     * }</pre>
     * <p>The result is only used if, parsed again by jsoup, no field is outside its form and
     * each form has the same fields as before.</p>
     *
     * @param html String the eForm HTML
     * @return String the fixed HTML, or null when that check fails
     * @since 2026-12-30
     */
    static String moveFormsAroundFields(String html) {
        // Parse the eForm HTML with jsoup, keeping its spacing as it is.
        Document document = Jsoup.parse(html);
        document.outputSettings().prettyPrint(false);

        // Note the fields of each form, to compare after the fix.
        List<List<Integer>> fields = fieldsPerForm(document);

        // Move each form that has fields outside it.
        for (FormElement form : document.select("form").forms()) {
            List<Element> outside = fieldsOutside(form);
            if (!outside.isEmpty()) {
                moveForm(form, outside.getLast());
            }
        }

        // Parse the fixed HTML again: no field may be outside its form, and each form must have the
        // same fields as before.
        String fixedHtml = document.outerHtml();
        Document fixed = Jsoup.parse(fixedHtml);
        if (hasFieldsOutsideForms(fixed) || !fieldsPerForm(fixed).equals(fields)) {
            return null;
        }
        return fixedHtml;
    }

    /**
     * In the parsed HTML, puts the form tag around everything from the element holding the form
     * to the element holding its last field, and removes the old form tag.
     *
     * @param form FormElement the form
     * @param lastField Element the last of its fields that is outside it
     */
    private static void moveForm(FormElement form, Element lastField) {
        // Find the closest element that contains both the form and its last field.
        Element holder = form.parent();
        while (!lastField.parents().contains(holder)) {
            holder = holder.parent();
        }

        // Find which children of holder contain the form and the last field.
        int from = childOf(holder, form).siblingIndex();
        int to = childOf(holder, lastField).siblingIndex();

        // If the form comes after its last field, leave it: the check after the move refuses the fix.
        if (from > to) {
            return;
        }

        // Wrap those children in a copy of the form tag, with the same attributes.
        Element newForm = form.shallowClone();
        newForm.appendChildren(new ArrayList<>(holder.childNodes().subList(from, to + 1)));
        holder.insertChildren(from, newForm);

        // Remove the old form tag, but keep what is inside it.
        form.unwrap();
    }

    /**
     * Finds the fields that belong to the form but are not inside it.
     *
     * <p>When jsoup parses the HTML, it lists every field between {@code <form>} and
     * {@code </form>} as the form's field ({@code form.elements()}), even fields it had to leave
     * outside the form. A field is outside when {@code closest("form")} is not this form.</p>
     *
     * @param form FormElement a form
     * @return List of those fields, in page order
     */
    private static List<Element> fieldsOutside(FormElement form) {
        List<Element> outside = new ArrayList<>();
        for (Element field : form.elements()) {
            if (field.closest("form") != form) {
                outside.add(field);
            }
        }
        return outside;
    }

    /**
     * Lists the fields of each form by their position among all fields in the page, so two
     * fields with the same name are still told apart. Moving a form tag does not change the
     * order of the fields, so a correct fix gives the same lists.
     *
     * @param document Document the parsed HTML
     * @return List of the positions of the fields jsoup lists for each form, in page order
     */
    private static List<List<Integer>> fieldsPerForm(Document document) {
        List<Element> allFields = new ArrayList<>();
        for (Element element : document.getAllElements()) {
            if (element.tag().isFormListed()) {
                allFields.add(element);
            }
        }

        List<List<Integer>> fields = new ArrayList<>();
        for (FormElement form : document.select("form").forms()) {
            List<Integer> formFields = new ArrayList<>();
            for (Element field : form.elements()) {
                formFields.add(allFields.indexOf(field));
            }
            fields.add(formFields);
        }
        return fields;
    }

    /**
     * @param holder Element an element in the parsed HTML
     * @param element Element an element inside holder
     * @return Element the direct child of holder that is or contains element
     */
    private static Element childOf(Element holder, Element element) {
        while (element.parent() != holder) {
            element = element.parent();
        }
        return element;
    }

    public String getRealPath() {
        return realPath;
    }

    public void setRealPath(String realPath) {
        this.realPath = realPath;
    }    

}
