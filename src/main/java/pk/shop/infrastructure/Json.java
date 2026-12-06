package pk.shop.infrastructure;

import java.util.*;

/** Minimal strict JSON codec for provider boundaries; no model output is executed. */
public final class Json {
    private Json(){ }
    public static String encode(Object value){
        if(value==null)return "null";if(value instanceof Boolean||value instanceof Number)return value.toString();
        if(value instanceof Map<?,?> map){StringJoiner out=new StringJoiner(",","{","}");map.forEach((k,v)->out.add(encode(k.toString())+":"+encode(v)));return out.toString();}
        if(value instanceof Collection<?> list){StringJoiner out=new StringJoiner(",","[","]");list.forEach(v->out.add(encode(v)));return out.toString();}
        StringBuilder b=new StringBuilder("\"");for(char c:value.toString().toCharArray()){switch(c){case '"'->b.append("\\\"");case '\\'->b.append("\\\\");case '\n'->b.append("\\n");case '\r'->b.append("\\r");case '\t'->b.append("\\t");default->{if(c<32)b.append(String.format("\\u%04x",(int)c));else b.append(c);}}}return b.append('"').toString();
    }
    public static Object parse(String text){Parser parser=new Parser(text);Object value=parser.value(0);parser.space();if(parser.i!=text.length())throw new IllegalArgumentException("Invalid JSON response.");return value;}
    private static final class Parser{
        final String text;int i;Parser(String text){this.text=text;}
        void space(){while(i<text.length()&&Character.isWhitespace(text.charAt(i)))i++;}
        char take(){if(i>=text.length())throw new IllegalArgumentException("Incomplete JSON response.");return text.charAt(i++);}
        Object value(int depth){if(depth>50)throw new IllegalArgumentException("Response is too deeply nested.");space();char c=take();if(c=='"')return string();
            if(c=='{'){Map<String,Object> map=new LinkedHashMap<>();space();if(i<text.length()&&text.charAt(i)=='}'){i++;return map;}while(true){space();if(take()!='"')throw new IllegalArgumentException("Invalid object key.");String key=string();space();if(take()!=':')throw new IllegalArgumentException("Invalid object value.");map.put(key,value(depth+1));space();char next=take();if(next=='}')return map;if(next!=',')throw new IllegalArgumentException("Invalid object separator.");}}
            if(c=='['){List<Object> list=new ArrayList<>();space();if(i<text.length()&&text.charAt(i)==']'){i++;return list;}while(true){list.add(value(depth+1));space();char next=take();if(next==']')return list;if(next!=',')throw new IllegalArgumentException("Invalid array separator.");}}
            int start=i-1;while(i<text.length()&&",]} \n\r\t".indexOf(text.charAt(i))<0)i++;String token=text.substring(start,i);return switch(token){case "true"->true;case "false"->false;case "null"->null;default->{try{yield new java.math.BigDecimal(token);}catch(Exception e){throw new IllegalArgumentException("Invalid JSON value.");}}};
        }
        String string(){StringBuilder b=new StringBuilder();while(true){char c=take();if(c=='"')return b.toString();if(c=='\\'){char escaped=take();switch(escaped){case '"','\\','/'->b.append(escaped);case 'b'->b.append('\b');case 'f'->b.append('\f');case 'n'->b.append('\n');case 'r'->b.append('\r');case 't'->b.append('\t');case 'u'->{if(i+4>text.length())throw new IllegalArgumentException("Invalid Unicode escape.");b.append((char)Integer.parseInt(text.substring(i,i+4),16));i+=4;}default->throw new IllegalArgumentException("Invalid JSON escape.");}}else{if(c<32)throw new IllegalArgumentException("Invalid JSON string.");b.append(c);}}}
    }
}
