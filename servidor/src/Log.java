import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Escreve cada mensagem no console e no arquivo servidor-<porta>.log
public class Log
{
	private static final DateTimeFormatter FORMATO =
	DateTimeFormatter.ofPattern ("yyyy-MM-dd HH:mm:ss.SSS");

	private static PrintWriter arquivo = null;

	public static synchronized void abrir (String porta)
	{
		try
		{
			Log.arquivo =
			new PrintWriter (new FileWriter ("servidor-"+porta+".log", true), true);
		}
		catch (Exception erro)
		{
			System.err.println ("Nao foi possivel criar o arquivo de log; so havera log no console.");
		}
	}

	public static synchronized void registrar (String mensagem)
	{
		String linha = "["+LocalDateTime.now().format(FORMATO)+"] "+mensagem;

		System.out.println (linha);

		if (Log.arquivo!=null)
			Log.arquivo.println (linha);
	}
}
