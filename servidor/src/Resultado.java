// Servidor -> Cliente: o vetor resultante da ultima ordenacao/mergeamento.
public class Resultado extends Comunicado
{
	private byte[] vetorResultante;

	public Resultado (byte[] vetorResultante) throws Exception
	{
		if (vetorResultante==null)
			throw new Exception ("Vetor ausente");

		this.vetorResultante = vetorResultante;
	}

	public byte[] getVetorResultante ()
	{
		return this.vetorResultante;
	}

	public String toString ()
	{
		return "Resultado com "+this.vetorResultante.length+" itens";
	}
}
