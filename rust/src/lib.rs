//! Arabic-aware search: ignores diacritics and common spelling differences.

use jni::objects::{JClass, JString};
use jni::sys::{jboolean, JNI_FALSE};
use jni::JNIEnv;

pub fn normalize(s: &str) -> String {
    s.chars()
        .filter(|&c| !matches!(c, '\u{0610}'..='\u{061A}' | '\u{064B}'..='\u{065F}' | '\u{0670}' | '\u{06D6}'..='\u{06ED}' | '\u{0640}'))
        .map(|c| match c {
            'أ' | 'إ' | 'آ' | 'ٱ' => 'ا',
            'ى' => 'ي',
            'ة' => 'ه',
            'ؤ' => 'و',
            'ئ' => 'ي',
            _ => c,
        })
        .flat_map(char::to_lowercase)
        .collect()
}

/// True when every word of the query appears in the text.
pub fn found(text: &str, query: &str) -> bool {
    let text = normalize(text);
    let query = normalize(query);
    let mut words = query.split_whitespace().peekable();
    words.peek().is_some() && words.all(|w| text.contains(w))
}

#[no_mangle]
pub extern "system" fn Java_com_stringlite_app_TextSearch_matches<'a>(
    mut env: JNIEnv<'a>,
    _class: JClass<'a>,
    text: JString<'a>,
    query: JString<'a>,
) -> jboolean {
    let text: String = match env.get_string(&text) {
        Ok(s) => s.into(),
        Err(_) => return JNI_FALSE,
    };
    let query: String = match env.get_string(&query) {
        Ok(s) => s.into(),
        Err(_) => return JNI_FALSE,
    };
    found(&text, &query) as jboolean
}

#[cfg(test)]
mod tests {
    use super::found;

    #[test]
    fn ignores_diacritics_and_hamza() {
        assert!(found("أَحْلَامُ المَدِينَةِ", "احلام المدينه"));
        assert!(found("قصيــدة الهوى", "قصيدة الهوي"));
        assert!(!found("قصيدة", "مقال"));
        assert!(!found("قصيدة", "   "));
    }
}
