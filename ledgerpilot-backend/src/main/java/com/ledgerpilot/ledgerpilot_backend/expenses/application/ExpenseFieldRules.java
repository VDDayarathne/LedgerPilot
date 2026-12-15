package com.ledgerpilot.ledgerpilot_backend.expenses.application;

import com.ledgerpilot.ledgerpilot_backend.expenses.application.FormContracts.*;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static com.ledgerpilot.ledgerpilot_backend.expenses.application.ExpenseSettings.error;

/** No expression parsing, reflection, code execution, regex rules or SQL. Bounded, explainable comparisons. */
@Component
public class ExpenseFieldRules {
    private static final Set<String> TYPES=Set.of("TEXT","NUMBER","DECIMAL","DATE","SELECT","CHECKBOX");
    private static final String DECIMAL="-?(?:0|[1-9][0-9]{0,14})(?:\\.[0-9]{1,4})?";
    public void validateConditions(Conditions group){condition(group);}
    public boolean matchesConditions(Conditions group,Context context){return matches(group,context);}
    public void validate(Definition d){
        var keys=new HashSet<String>();for(var f:d.fields()){
            if(!keys.add(f.key()))throw error(422,"FORM_DUPLICATE_KEY","Field keys must be unique.");
            if(!TYPES.contains(f.type()))throw error(422,"FORM_TYPE","Choose a supported field type.");
            if(f.type().equals("SELECT")){if(f.options()==null||f.options().isEmpty()||new HashSet<>(f.options()).size()!=f.options().size()||f.options().stream().anyMatch(s->!s.equals(s.trim())))throw error(422,"FORM_OPTIONS","Dropdown choices must be nonempty, unique and trimmed.");}
            else if(f.options()!=null&&!f.options().isEmpty())throw error(422,"FORM_OPTIONS","Only dropdown fields can define choices.");
            if(!f.type().equals("TEXT")&&f.maxLength()!=null)throw error(422,"FORM_LENGTH","Only text fields support maximum length.");
            if(f.minimum()!=null||f.maximum()!=null){if(!Set.of("NUMBER","DECIMAL","DATE").contains(f.type()))throw error(422,"FORM_RANGE","Only numbers and dates support bounds.");try{if(f.minimum()!=null)typed(f,f.minimum());if(f.maximum()!=null)typed(f,f.maximum());if(f.minimum()!=null&&f.maximum()!=null&&compare(f.type(),f.minimum(),f.maximum())>0)throw new IllegalArgumentException();}catch(RuntimeException e){throw error(422,"FORM_RANGE","Use valid ordered bounds for "+f.label()+".");}}
            condition(f.visibleWhen());condition(f.requiredWhen());
        }
    }
    private void condition(Conditions group){if(group==null)return;if(!Set.of("ALL","ANY").contains(group.mode()))throw error(422,"RULE_GROUP","Use ALL or ANY conditions.");
        for(var c:group.conditions()){
            if(!Set.of("categoryId","departmentId","currency","total").contains(c.fact()))throw error(422,"RULE_FACT","Rules can compare category, department, currency or reviewed total only.");
            if(!Set.of("EQ","NE","GT","GTE","LT","LTE").contains(c.operator())||!c.fact().equals("total")&&!Set.of("EQ","NE").contains(c.operator()))throw error(422,"RULE_OPERATOR","Use equality for categories/departments/currencies, and numeric comparisons for totals.");
            if(c.fact().equals("total")&&!c.value().matches(DECIMAL))throw error(422,"RULE_VALUE","Use an exact decimal total with at most four decimal places.");
            if(c.fact().equals("currency")&&!c.value().matches("[A-Z]{3}"))throw error(422,"RULE_VALUE","Use a three-letter uppercase currency.");
        }
    }
    public Evaluation evaluate(Definition d,Context context,Map<String,String> values,boolean submission){
        Map<String,String> errors=new LinkedHashMap<>();var keys=d.fields().stream().map(Field::key).toList();
        if(values.size()>30||values.keySet().stream().anyMatch(k->!keys.contains(k)))throw error(422,"FORM_UNKNOWN_FIELD","Values contain unrecognized fields. Adopt the current form before saving.");
        List<FieldState> states=new ArrayList<>();for(var f:d.fields()){
            boolean visible=matches(f.visibleWhen(),context),required=visible&&(f.required()||f.requiredWhen()!=null&&matches(f.requiredWhen(),context));
            states.add(new FieldState(f.key(),f.label(),visible,required,!visible?"Hidden: visibility conditions did not match.":required?"Required: base requirement or conditional rule matched.":"Visible and optional."));
            String value=values.get(f.key());if(value==null||value.isBlank()){if(submission&&required)errors.put(f.key(),f.label()+" is required.");continue;}
            if(value.length()>1000){errors.put(f.key(),f.label()+" exceeds 1,000 characters.");continue;}
            try{typed(f,value);if(f.minimum()!=null&&compare(f.type(),value,f.minimum())<0||f.maximum()!=null&&compare(f.type(),value,f.maximum())>0)throw new IllegalArgumentException();}
            catch(RuntimeException ex){errors.put(f.key(),"Check "+f.label()+": use "+f.type().toLowerCase(Locale.ROOT)+" values"+(f.minimum()!=null?" from "+f.minimum():"")+(f.maximum()!=null?" up to "+f.maximum():"")+".");}
        }return new Evaluation(errors.isEmpty(),states,errors);
    }
    private void typed(Field f,String v){switch(f.type()){
        case "TEXT"->{if(v.length()>(f.maxLength()==null?1000:f.maxLength()))throw new IllegalArgumentException();}
        case "NUMBER"->{if(!v.matches("-?(?:0|[1-9][0-9]{0,14})"))throw new IllegalArgumentException();}
        case "DECIMAL"->{if(!v.matches(DECIMAL))throw new IllegalArgumentException();}
        case "DATE"->{var date=LocalDate.parse(v);if(!date.toString().equals(v)||date.getYear()<1000||date.getYear()>9999)throw new IllegalArgumentException();}
        case "SELECT"->{if(!f.options().contains(v))throw new IllegalArgumentException();}
        case "CHECKBOX"->{if(!Set.of("true","false").contains(v))throw new IllegalArgumentException();}
        default->throw new IllegalArgumentException();
    }}
    private int compare(String type,String a,String b){return type.equals("DATE")?LocalDate.parse(a).compareTo(LocalDate.parse(b)):new BigDecimal(a).compareTo(new BigDecimal(b));}
    private boolean matches(Conditions g,Context context){if(g==null)return true;var results=g.conditions().stream().map(c->{String actual=switch(c.fact()){case "categoryId"->context.categoryId();case "departmentId"->context.departmentId();case "currency"->context.currency();case "total"->context.total();default->null;};if(actual==null)return c.operator().equals("NE");int n=c.fact().equals("total")?new BigDecimal(actual).compareTo(new BigDecimal(c.value())):actual.compareTo(c.value());return switch(c.operator()){case "EQ"->n==0;case "NE"->n!=0;case "GT"->n>0;case "GTE"->n>=0;case "LT"->n<0;case "LTE"->n<=0;default->false;};}).toList();return g.mode().equals("ALL")?results.stream().allMatch(Boolean::booleanValue):results.stream().anyMatch(Boolean::booleanValue);}
}
